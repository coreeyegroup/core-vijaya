package in.coreeye.corevijaya.operations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.billing.BillingModels;
import in.coreeye.corevijaya.billing.BillingService;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.DomainException;
import in.coreeye.corevijaya.patient.PatientModels;
import in.coreeye.corevijaya.patient.PatientService;
import in.coreeye.corevijaya.setup.ChecklistModels;
import in.coreeye.corevijaya.setup.ChecklistService;
import in.coreeye.corevijaya.setup.ImportModels;
import in.coreeye.corevijaya.setup.ImportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Phase 7: lists from Excel with a check and an undo, and training (docs/vijaya/PHASE-7.md). */
class DataAndTrainingTest extends ClinicTestBase {

    @Autowired ImportService imports;
    @Autowired ChecklistService checklists;
    @Autowired BillingService billing;
    @Autowired PatientService patients;

    private static ImportModels.ImportRow row(int line, String... keysAndValues) {
        Map<String, String> v = new java.util.HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            v.put(keysAndValues[i], keysAndValues[i + 1]);
        }
        return new ImportModels.ImportRow(line, v);
    }

    private ImportModels.ImportDone run(Actor a, String kind, UUID centre, UUID batch, ImportModels.ImportRow... rows) {
        newRequest();
        return imports.run(a, new ImportModels.RunImport(kind, List.of(centre), List.of(rows), "list.xlsx", batch));
    }

    private BigPrice price(UUID centre, String code) {
        return billing.tariff(actor("admin"), centre, true).stream().filter(t -> t.code().equals(code)).findFirst()
                .map(t -> new BigPrice(t.price().intValue(), t.gstRate().intValue(), t.status(), t)).orElse(null);
    }

    private record BigPrice(int price, int gst, String status, BillingModels.TariffItemView item) {
    }

    @Test
    void pricesAreCheckedSavedAndTakenBack() {
        in(clinic("price"), () -> {
            UUID vjn = centre("VJN");
            Actor admin = actor("admin");
            int old = price(vjn, "CONSULT_NEW").price();
            var rows = new ImportModels.ImportRow[] {
                    row(2, "name", "Consultation, new patient", "code", "consult new", "price", "₹ 1,750/-"),
                    row(3, "name", "Blue block coating", "price", "900", "gst", "0.18", "category", "glasses"),
                    row(4, "name", "No price"), row(5, "name", "Odd tax", "price", "10", "gst", "7"),
                    row(6, "name", "Blue  block coating", "price", "1")};
            var check = imports.check(admin, new ImportModels.CheckImport("PRICES", List.of(vjn), List.of(rows)));
            assertThat(check).extracting(ImportModels.ImportRowResult::status).containsExactly("CHANGE", "NEW", "ERROR", "ERROR", "ERROR");
            assertThat(price(vjn, "CONSULT_NEW").price()).as("checking saves nothing").isEqualTo(old);

            var done = run(admin, "PRICES", vjn, null, rows);
            assertThat(price(vjn, "CONSULT_NEW").price()).isEqualTo(1750);
            assertThat(price(vjn, "BLUE_BLOCK_COATING")).satisfies(p -> {
                assertThat(p.price()).isEqualTo(900);
                assertThat(p.gst()).isEqualTo(18);
                assertThat(p.item().category()).isEqualTo("OPTICAL");
            });
            assertThat(run(admin, "PRICES", vjn, null, rows).rows()).extracting(ImportModels.ImportRowResult::status)
                    .as("the same file again").startsWith("SAME", "SAME");

            // One price was changed by hand since: it stays. The rest goes back.
            var coating = price(vjn, "BLUE_BLOCK_COATING").item();
            billing.updateTariffItem(admin, vjn, coating.id(), new BillingModels.UpdateTariffItem("Coating", coating.price(), coating.gstRate(), null, "ACTIVE", coating.version()));
            var undone = imports.undo(admin, done.batchId());
            assertThat(undone.undone()).isEqualTo(1);
            assertThat(undone.kept()).hasSize(1).first().asString().contains("changed again");
            assertThat(price(vjn, "CONSULT_NEW").price()).isEqualTo(old);

            Actor desk = actor("reception.vjn");
            assertThatThrownBy(() -> run(desk, "PRICES", vjn, null, rows)).isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> run(desk, "PATIENTS", vjn, null, rows)).isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> imports.batches(desk)).isInstanceOf(DomainException.class);
        });
    }

    @Test
    void oldPatientsAreFoundByTheirOldNumberAndStayWhenUsed() {
        in(clinic("old"), () -> {
            UUID vjn = centre("VJN");
            UUID ndh = centre("NDH");
            Actor admin = actor("admin");
            var rows = new ImportModels.ImportRow[] {
                    row(2, "oldNumber", "4521", "name", "Lakshmi Devi", "sex", "F", "age", "62", "seenOn", "02/03/2020", "mobile", "+91 90000 11111"),
                    row(3, "oldNumber", "4522", "name", "Ravi", "birthDate", "14/05/1961", "mobile", "12"),
                    row(4, "oldNumber", "4523", "name", "Wrong date", "birthDate", "31/02/1961"),
                    row(5, "oldNumber", "4521", "name", "Twice")};
            var done = run(admin, "PATIENTS", vjn, null, rows);
            assertThat(done.rows()).extracting(ImportModels.ImportRowResult::status).containsExactly("NEW", "NEW", "ERROR", "ERROR");
            assertThat(done.rows().get(1).message()).contains("mobile number left out");
            PatientModels.PatientView lakshmi = patients.search(actor("reception.ndh"), "4521", 10).getFirst();
            assertThat(lakshmi.fullName()).isEqualTo("Lakshmi Devi");
            assertThat(lakshmi.birthDate().getYear()).as("62 years old in 2020").isEqualTo(1958);
            assertThat(lakshmi.mobile()).isEqualTo("9000011111");
            assertThat(run(admin, "PATIENTS", vjn, null, rows[0]).rows().getFirst().status()).as("again").isEqualTo("SKIP");
            assertThat(run(admin, "PATIENTS", ndh, null, row(2, "oldNumber", "4521", "name", "Somebody Else", "age", "20")).rows().getFirst().status())
                    .as("the other branch had its own numbers").isEqualTo("NEW");

            patients.recordConsent(actor("reception.vjn"), lakshmi.id(), new PatientModels.RecordConsent("CARE_AND_RECORDS", true, "VERBAL", null));
            var undone = imports.undo(admin, done.batchId());
            assertThat(undone.undone()).isEqualTo(1);
            assertThat(undone.kept()).hasSize(1).first().asString().contains("already has records");
            assertThat(patients.search(admin, "4522", 10)).isEmpty();
        });
    }

    @Test
    void staffGetTheirLoginsWithinTheRightsOfThePersonWhoImports() {
        in(clinic("staff"), () -> {
            UUID vjn = centre("VJN");
            var rows = new ImportModels.ImportRow[] {
                    row(2, "givenName", "Asha Rao", "job", "Receptionist", "branch", "Vijayanagar", "mobile", "9000000001"),
                    row(3, "givenName", "Kiran", "familyName", "Shetty", "job", "doctor", "branch", "both", "email", "kiran@example.invalid"),
                    row(4, "givenName", "Nobody", "job", "Pilot", "branch", "VJN"),
                    row(5, "givenName", "Lost", "job", "Accountant", "branch", "Mysuru")};
            assertThat(run(actor("manager.vjn"), "STAFF", vjn, null, rows[1]).rows().getFirst().status()).as("a manager cannot add a doctor").isEqualTo("ERROR");
            newRequest();
            var done = run(actor("admin"), "STAFF", vjn, null, rows);
            assertThat(done.rows()).extracting(ImportModels.ImportRowResult::status).containsExactly("NEW", "NEW", "ERROR", "ERROR");
            assertThat(done.rows().get(1).message()).contains("VJN").contains("NDH").contains("Registration number missing");
            assertThat(done.logins()).hasSize(2).allMatch(l -> l.temporaryPassword().equals("Temporary1234Ab"));
            assertThat(run(actor("admin"), "STAFF", vjn, null, rows[0]).rows().getFirst().status()).isEqualTo("SKIP");
            newRequest();
            assertThat(imports.undo(actor("admin"), done.batchId()).undone()).isEqualTo(2);
            assertThat(count("select count(*) from iam.user_account u join workforce.person p on p.id = u.person_id where p.family_name in ('Rao', 'Shetty') and u.status = 'ACTIVE'")).isZero();
        });
    }

    @Test
    void trainingIsTickedByThePersonAndConfirmedByTheBranch() {
        in(clinic("train"), () -> {
            UUID vjn = centre("VJN");
            Actor desk = actor("reception.vjn");
            Actor manager = actor("manager.vjn");
            assertThat(checklists.mine(desk)).singleElement().satisfies(t -> assertThat(t.checklistCode()).isEqualTo("JOB_RECEPTION"));
            checklists.mark(desk, "JOB_RECEPTION", tick("REGISTER", desk));
            assertThat(checklists.mine(desk).getFirst().done()).isEqualTo(1);
            assertThatThrownBy(() -> checklists.mark(desk, "JOB_RECEPTION", tick("TRAINED", desk))).as("not by themselves").isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> checklists.mark(actor("manager.ndh"), "JOB_RECEPTION", tick("TRAINED", desk))).as("other branch").isInstanceOf(DomainException.class);
            newRequest();
            checklists.mark(manager, "JOB_RECEPTION", tick("TRAINED", desk));
            assertThat(checklists.ofBranch(manager, vjn)).filteredOn(t -> t.personId().equals(desk.personId())).singleElement()
                    .satisfies(t -> assertThat(t.trained()).isTrue());
            assertThatThrownBy(() -> checklists.ofBranch(desk, vjn)).isInstanceOf(DomainException.class);
            // Every role of the clinic that works with patients has a guide.
            assertThat(VijayaSetup.ROLES.keySet()).filteredOn(r -> !r.equals(VijayaSetup.DEVELOPER) && !r.equals(VijayaSetup.CLINICAL_VIEW))
                    .allMatch(r -> checklists.lists().stream().anyMatch(l -> l.roles().contains(r)));
        });
    }

    private static ChecklistModels.SetCheckMark tick(String item, Actor person) {
        return new ChecklistModels.SetCheckMark(item, "DONE", null, person.personId(), null, null);
    }
}
