package in.coreeye.corevijaya.operations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import in.coreeye.corevijaya.iam.StaffAccessModels;
import in.coreeye.corevijaya.iam.StaffAccessService;
import in.coreeye.corevijaya.insurance.InsuranceModels;
import in.coreeye.corevijaya.insurance.InsuranceService;
import in.coreeye.corevijaya.inventory.InventoryModels;
import in.coreeye.corevijaya.inventory.InventoryService;
import in.coreeye.corevijaya.inventory.PurchaseModels;
import in.coreeye.corevijaya.inventory.PurchaseService;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.DomainException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.kernel.TenantContext;
import in.coreeye.corevijaya.messages.MessageModels;
import in.coreeye.corevijaya.messages.MessageService;
import in.coreeye.corevijaya.patient.PatientModels;
import in.coreeye.corevijaya.patient.PatientService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Phase 10: optional modules, purchase orders, allergies, insurance claims and reminders (ADR-0025). */
class OptionalModulesTest extends ClinicTestBase {

    @Autowired AccessControl access;
    @Autowired StaffAccessService staffAccess;
    @Autowired InventoryService inventory;
    @Autowired PurchaseService purchases;
    @Autowired InsuranceService insurance;
    @Autowired MessageService messages;
    @Autowired PatientService patients;
    @Autowired VijayaDay day;

    private boolean can(String key, Permission p, UUID centre) {
        newRequest();
        return access.holds(actor(key), p, Scope.centre(centre));
    }

    private UUID role(String roleCode) {
        return jdbc.sql("select id from iam.role where code = :c").param("c", roleCode).query(UUID.class).single();
    }

    @Test
    void aModuleIsOffUntilSomebodySwitchesItOn() {
        UUID tenant = clinic("module");
        in(tenant, () -> assertThat(can("doctor.vjn", Permission.PHARMACY_PRESCRIBE, centre("VJN"))).as("off at the start").isFalse());
        assertThat(setup.setModule(code, "pharmacy", true)).containsExactly("pharmacy");
        assertThat(setup.setModule(code, "pharmacy", true)).as("again").containsExactly("pharmacy");
        newRequest();
        in(tenant, () -> {
            UUID vjn = centre("VJN");
            assertThat(can("doctor.vjn", Permission.PHARMACY_PRESCRIBE, vjn)).isTrue();
            assertThat(can("owner", Permission.INVENTORY_ITEM_MANAGE, vjn)).isTrue();
            assertThat(inventory.stores(actor("developer"), vjn)).singleElement().satisfies(s -> assertThat(s.storeType()).isEqualTo("PHARMACY"));
            newRequest();

            // The administrator gives the new job like any other.
            staffAccess.switchAccess(actor("admin"), actor("reception.vjn").userId(), new StaffAccessModels.SwitchAccess(role("VIJAYA_PHARMACY"), vjn, true, null, "Also pharmacy"));
            newRequest();
            Actor pharmacist = actor("reception.vjn");
            Actor developer = actor("developer");
            UUID store = inventory.stores(developer, vjn).getFirst().id();
            UUID item = inventory.createItem(developer, new InventoryModels.SaveItem("MOXI", "Moxifloxacin eye drops", "DRUG", "bottle", null, new BigDecimal("5"), new BigDecimal("150"),
                    "Moxifloxacin", null, null, "H", null, null, null, null, null, null, null, null, true, 5, null)).id();
            newRequest();

            UUID supplier = purchases.saveSupplier(pharmacist, null, new PurchaseModels.SaveSupplier("City Medicals", "080", null, null, null, null, "ACTIVE", null)).id();
            assertThatThrownBy(() -> purchases.saveSupplier(pharmacist, null, new PurchaseModels.SaveSupplier("CITY MEDICALS", null, null, null, null, null, "ACTIVE", null)))
                    .isInstanceOf(DomainException.class);
            var order = purchases.order(pharmacist, new PurchaseModels.CreatePurchaseOrder(store, supplier, null, List.of(new PurchaseModels.PurchaseLineInput(item, 10, new BigDecimal("90")))));
            assertThat(order.totalCost()).isEqualByComparingTo("900");
            var early = receipt(store, item, order.id(), 4, "INV-1");
            assertThatThrownBy(() -> inventory.receive(pharmacist, early)).as("not approved").isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> purchases.decide(pharmacist, order.id(), new PurchaseModels.DecidePurchaseOrder(true, null, order.version()))).isInstanceOf(DomainException.class);
            newRequest();
            purchases.decide(actor("manager.vjn"), order.id(), new PurchaseModels.DecidePurchaseOrder(true, null, order.version()));
            newRequest();
            inventory.receive(pharmacist, early);
            assertThat(purchases.orders(pharmacist, vjn).getFirst().status()).isEqualTo("PARTLY_RECEIVED");
            inventory.receive(pharmacist, receipt(store, item, order.id(), 6, "INV-2"));
            assertThat(purchases.orders(pharmacist, vjn).getFirst()).satisfies(o -> {
                assertThat(o.status()).isEqualTo("RECEIVED");
                assertThat(o.lines().getFirst().receivedQty()).isEqualTo(10);
            });
        });
        setup.setModule(code, "optical", true);
        assertThat(setup.setModule(code, "pharmacy", false)).as("stock stays for the optical shop").containsExactly("optical");
        in(tenant, () -> {
            assertThat(can("doctor.vjn", Permission.PHARMACY_PRESCRIBE, centre("VJN"))).isFalse();
            assertThat(can("developer", Permission.INVENTORY_READ, centre("VJN"))).isTrue();
            assertThat(count("select count(*) from inventory.stock_batch")).as("nothing is deleted").isEqualTo(1);
        });
        for (String m : VijayaSetup.MODULES.keySet()) {
            setup.setModule(code, m, true);
        }
        assertThatThrownBy(() -> setup.setModule(code, "xray", true)).isInstanceOf(IllegalArgumentException.class);
    }

    private static InventoryModels.CreateReceipt receipt(UUID store, UUID item, UUID order, int quantity, String invoice) {
        return new InventoryModels.CreateReceipt(store, "City Medicals", invoice, LocalDate.now(),
                List.of(new InventoryModels.ReceiptLineInput(item, "B1", LocalDate.now().plusYears(1), quantity, new BigDecimal("90"), new BigDecimal("150"))), order);
    }

    @Test
    void allergiesClaimsAndReminders() {
        UUID tenant = clinic("extra");
        day.load(code);
        setup.setModule(code, "insurance", true);
        setup.setModule(code, "messages", true);
        newRequest();
        in(tenant, () -> {
            UUID vjn = centre("VJN");
            Actor doctor = actor("doctor.vjn");
            Actor desk = actor("reception.vjn");
            UUID patient = jdbc.sql("select patient_id from eyecare.visit where centre_id = :c order by token_no limit 1").param("c", vjn).query(UUID.class).single();

            patients.noteAllergy(actor("optometrist.vjn"), patient, new PatientModels.NoteAllergy("NONE_KNOWN", null, null));
            var known = patients.noteAllergy(doctor, patient, new PatientModels.NoteAllergy("ALLERGY", "Sulfa", "Rash"));
            assertThat(known).as("the earlier answer is replaced").singleElement().satisfies(a -> assertThat(a.name()).isEqualTo("Sulfa"));
            assertThat(patients.allergies(actor("doctor.ndh"), patient)).as("the other branch sees it").hasSize(1);
            assertThatThrownBy(() -> patients.allergies(desk, patient)).isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> patients.noteAllergy(doctor, patient, new PatientModels.NoteAllergy("NONE_KNOWN", null, null))).isInstanceOf(DomainException.class);
            assertThat(patients.endAllergy(doctor, patient, known.getFirst().id(), new PatientModels.EndAllergy("Wrong patient"))).isEmpty();

            Actor counsellor = actor("counsellor.vjn");
            UUID payer = insurance.savePayer(counsellor, null, new InsuranceModels.SavePayer("Star Health", "INSURER", null, "ACTIVE", null)).id();
            var claim = insurance.start(counsellor, vjn, new InsuranceModels.StartClaim(patient, payer, null, "P1", null, "Cataract surgery, right eye", "PREAUTH_SENT",
                    new BigDecimal("30000"), LocalDate.now().plusDays(2), null)).claim();
            assertThatThrownBy(() -> insurance.move(counsellor, claim.id(), move("SETTLED", "1", claim.version()))).as("a step too far").isInstanceOf(DomainException.class);
            var approved = insurance.move(counsellor, claim.id(), move("PREAUTH_APPROVED", "25000", claim.version())).claim();
            Actor accounts = actor("accounts.vjn");
            var sent = insurance.move(accounts, claim.id(), move("CLAIM_SENT", null, approved.version())).claim();
            var settled = insurance.move(accounts, claim.id(), move("SETTLED", "24000", sent.version()));
            assertThat(settled.claim().approvedAmount()).isEqualByComparingTo("25000");
            assertThat(settled.claim().settledAmount()).isEqualByComparingTo("24000");
            assertThat(settled.events()).hasSize(4);
            assertThatThrownBy(() -> insurance.claims(desk, vjn)).isInstanceOf(DomainException.class);
            assertThatThrownBy(() -> insurance.claims(counsellor, centre("NDH"))).isInstanceOf(DomainException.class);

            LocalDate tomorrow = LocalDate.now().plusDays(1);
            jdbc.sql("""
                    insert into eyecare.appointment (tenant_id, centre_id, patient_id, appointment_date, slot_time, visit_type, source, created_by)
                    values (:t, :c, :p, :d, time '17:30', 'REVIEW', 'PHONE', :by)""").param("t", tenant).param("c", vjn).param("p", patient).param("d", tomorrow)
                    .param("by", desk.userId()).update();
            MessageModels.Reminder r = messages.reminders(desk, vjn, tomorrow).stream().filter(x -> x.kind().equals("APPOINTMENT") && x.patientId().equals(patient)).findFirst().orElseThrow();
            assertThat(r.consent()).isEqualTo("NOT_ASKED");
            assertThat(r.text()).contains("5:30", "Vijayanagar").doesNotContain("{");
            var bySms = new MessageModels.MarkSent("APPOINTMENT", r.sourceRef(), "SMS");
            assertThatThrownBy(() -> messages.sent(desk, vjn, bySms)).as("not without consent").isInstanceOf(DomainException.class);
            patients.recordConsent(desk, patient, new PatientModels.RecordConsent("MESSAGES", true, "VERBAL", null));
            messages.sent(desk, vjn, bySms);
            assertThat(messages.reminders(desk, vjn, tomorrow)).anyMatch(x -> "SMS".equals(x.lastChannel()));
            assertThatThrownBy(() -> messages.saveTemplate(desk, vjn, new MessageModels.MessageTemplate("APPOINTMENT", "Hello {name}"))).isInstanceOf(DomainException.class);
            newRequest();
            messages.saveTemplate(actor("admin"), vjn, new MessageModels.MessageTemplate("APPOINTMENT", "Namaste {name}, see you on {date}"));
            newRequest();
            assertThat(messages.reminders(desk, vjn, tomorrow)).anyMatch(x -> x.text().startsWith("Namaste"));
        });
        assertThat(TenantContext.callAs(tenant, () -> count("select count(*) from messages.sent"))).isEqualTo(1);
    }

    private static InsuranceModels.MoveClaim move(String status, String amount, int version) {
        return new InsuranceModels.MoveClaim(status, amount == null ? null : new BigDecimal(amount), null, null, null, null, version);
    }
}
