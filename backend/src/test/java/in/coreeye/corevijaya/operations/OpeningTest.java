package in.coreeye.corevijaya.operations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import java.util.stream.Collectors;

import in.coreeye.corevijaya.billing.BillingService;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.DomainException;
import in.coreeye.corevijaya.org.OrgModels;
import in.coreeye.corevijaya.org.OrgService;
import in.coreeye.corevijaya.setup.ChecklistModels;
import in.coreeye.corevijaya.setup.ChecklistService;
import in.coreeye.corevijaya.setup.ImportService;
import in.coreeye.corevijaya.setup.OpeningModels;
import in.coreeye.corevijaya.setup.OpeningService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Phases 8 and 9: opening a branch, and the second branch working like the first. */
class OpeningTest extends ClinicTestBase {

    @Autowired OpeningService opening;
    @Autowired ChecklistService checklists;
    @Autowired ImportService imports;
    @Autowired OrgService org;
    @Autowired BillingService billing;
    @Autowired VijayaDay day;

    private String state(Actor a, UUID centre, String check) {
        return opening.readiness(a, centre).stream().filter(c -> c.code().equals(check)).findFirst().orElseThrow().state();
    }

    @Test
    void aBranchSeesWhatIsMissingAndProblemsAreNotForgotten() {
        in(clinic("open"), () -> {
            UUID vjn = centre("VJN");
            UUID ndh = centre("NDH");
            Actor manager = actor("manager.vjn");
            Actor desk = actor("reception.vjn");
            assertThat(opening.readiness(manager, vjn).stream().collect(Collectors.toMap(OpeningModels.ReadyCheck::code, OpeningModels.ReadyCheck::state)))
                    .containsEntry("PRICES", "OK").containsEntry("STAFF", "OK").containsEntry("GST", "LOOK").containsEntry("PROBLEMS", "OK");
            assertThatThrownBy(() -> opening.readiness(manager, ndh)).isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> opening.readiness(desk, vjn)).isInstanceOf(DomainException.class);

            jdbc.sql("update billing.tariff_item set status = 'RETIRED' where centre_id = :c").param("c", vjn).update();
            assertThat(state(manager, vjn, "PRICES")).isEqualTo("MISSING");

            UUID problem = opening.report(desk, vjn, new OpeningModels.ReportProblem("Printer is silent", null, "STOPS_WORK")).id();
            assertThat(state(manager, vjn, "PROBLEMS")).isEqualTo("MISSING");
            assertThatThrownBy(() -> opening.close(desk, problem, new OpeningModels.CloseProblem("x"))).isInstanceOf(DomainException.class);
            assertThat(opening.close(manager, problem, new OpeningModels.CloseProblem("Cable")).status()).isEqualTo("CLOSED");
            assertThat(opening.problems(desk, vjn)).singleElement().satisfies(p -> assertThat(p.answer()).isEqualTo("Cable"));

            var tick = new ChecklistModels.SetCheckMark("UPI", "PROBLEM", "No machine yet", null, vjn, null);
            assertThat(checklists.mark(manager, "READY", tick)).singleElement().satisfies(m -> assertThat(m.note()).isEqualTo("No machine yet"));
            assertThat(checklists.mark(manager, "READY", new ChecklistModels.SetCheckMark("UPI", "DONE", null, null, vjn, null))).hasSize(1);
            assertThat(checklists.marks(actor("manager.ndh"), "READY", null, ndh, null)).isEmpty();
            assertThatThrownBy(() -> checklists.mark(desk, "READY", tick)).isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> checklists.mark(manager, "DAILY", new ChecklistModels.SetCheckMark("CASH", "DONE", null, null, vjn, null))).as("needs a day").isInstanceOf(DomainException.class);
        });
    }

    @Test
    void theSecondBranchWorksLikeTheFirst() {
        UUID tenant = clinic("second");
        day.load(code);
        newRequest();
        in(tenant, () -> {
            UUID vjn = centre("VJN");
            UUID ndh = centre("NDH");
            Actor admin = actor("admin");
            OrgModels.CentreProfile first = org.centreProfile(admin, vjn);
            org.updatePrintSettings(admin, vjn, new OrgModels.PrintSettings("MM58", "A5", 45, first.version()));
            String name = org.centreProfile(admin, ndh).name();
            jdbc.sql("update billing.tariff_item set price = price + 1 where centre_id = :c").param("c", ndh).update();
            jdbc.sql("delete from billing.tariff_item t where centre_id = :c and not exists (select 1 from billing.bill_line l where l.tariff_item_id = t.id)").param("c", ndh).update();

            var copied = opening.copySettings(admin, ndh, new OpeningModels.CopySettings(vjn, true));
            assertThat(copied.problems()).isEmpty();
            assertThat(copied.pricesSaved()).isEqualTo(billing.tariff(admin, vjn, false).size());
            OrgModels.CentreProfile second = org.centreProfile(admin, ndh);
            assertThat(second.name()).as("the name is its own").isEqualTo(name);
            assertThat(second.letterheadMm()).isEqualTo(45);
            assertThat(second.tokenPaper()).isEqualTo("MM58");
            assertThat(opening.copySettings(admin, ndh, new OpeningModels.CopySettings(vjn, true)).pricesSaved()).as("a second time changes nothing").isZero();
            assertThat(imports.batches(admin)).singleElement().satisfies(b -> assertThat(b.fileName()).startsWith("Copied from"));
            newRequest();
            assertThatThrownBy(() -> opening.copySettings(actor("manager.ndh"), ndh, new OpeningModels.CopySettings(vjn, false))).isInstanceOf(DomainException.class);

            var together = opening.together(admin);
            assertThat(together.patientsSeenAtBoth()).isEqualTo(1);
            assertThat(together.staff()).extracting(OpeningModels.SharedPerson::name).anyMatch(n -> n.contains("both branches")).anyMatch(n -> n.contains("Accounts"));

            // The doctor of both branches is booked at both, half an hour apart.
            Actor desk = actor("reception.vjn");
            jdbc.sql("""
                    insert into eyecare.appointment (tenant_id, centre_id, patient_id, appointment_date, slot_time, visit_type, source, consultant_person_id, created_by)
                    select :t, c.id, (select id from patient.patient limit 1), current_date + 30, case c.code when 'VJN' then time '10:00' else time '10:30' end, 'NEW', 'PHONE', :d, :by
                    from org.centre c""").param("t", tenant).param("d", actor("doctor.both").personId()).param("by", desk.userId()).update();
            assertThat(opening.together(admin).clashes()).singleElement().satisfies(c -> assertThat(c.secondTime()).hasToString("10:30"));
        });
    }
}
