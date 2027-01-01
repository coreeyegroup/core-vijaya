package in.coreeye.corevijaya.operations;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import in.coreeye.corevijaya.billing.BillingModels;
import in.coreeye.corevijaya.billing.BillingService;
import in.coreeye.corevijaya.eyecare.EyeModels;
import in.coreeye.corevijaya.eyecare.VisitService;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.BusinessTime;
import in.coreeye.corevijaya.kernel.ConflictException;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.TenantContext;
import in.coreeye.corevijaya.org.OrgDirectory;
import in.coreeye.corevijaya.patient.PatientModels;
import in.coreeye.corevijaya.patient.PatientService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * A working day at both Vijaya branches for trying the screens: synthetic patients at every stage,
 * entered by the sample staff through the normal rules, and one patient who visits both branches.
 * Once a day. Only test patients (code TEST...), created by test logins; real patients are not visible here (ADR-0023).
 */
@Component
class VijayaDay {

    /** Given, family, sex, age. Invented names. */
    private static final String[][] PEOPLE = {
            {"Savitha", "Example", "FEMALE", "34"}, {"Mahesh", "Example", "MALE", "56"}, {"Kamala", "Example", "FEMALE", "68"},
            {"Rohan", "Example", "MALE", "22"}, {"Nisha", "Example", "FEMALE", "41"}, {"Devaraj", "Example", "MALE", "63"},
            {"Pooja", "Example", "FEMALE", "29"}};

    private final JdbcClient jdbc;
    private final OrgDirectory directory;
    private final PatientService patients;
    private final VisitService visits;
    private final BillingService billing;

    VijayaDay(JdbcClient jdbc, OrgDirectory directory, PatientService patients, VisitService visits, BillingService billing) {
        this.jdbc = jdbc;
        this.directory = directory;
        this.patients = patients;
        this.visits = visits;
        this.billing = billing;
    }

    int load(String tenantCode) {
        UUID tenant = directory.tenantIdByCode(tenantCode)
                .orElseThrow(() -> new NotFoundException("The organisation does not exist yet; run ops/vijaya-setup.sh first"));
        return TenantContext.callWithTestPatients(tenant, () -> {
            boolean today = jdbc.sql("select exists(select 1 from eyecare.visit where visit_date = :d)").param("d", BusinessTime.today())
                    .query(Boolean.class).single();
            if (today) {
                throw new ConflictException("sample-day.exists", "There are already test visits today; the test day is added only to an empty day");
            }
            Desk main = new Desk(tenantCode, "VJN");
            Desk second = new Desk(tenantCode, "NDH");
            int count = main.day() + second.day();

            // Seen at Vijayanagar in the morning, now waiting for the doctor at Nagadevanahalli.
            UUID both = main.register("Lakshmi", "Two-Branches", "FEMALE", "59");
            UUID morning = main.start(both, "NEW", "Blurred vision, left eye");
            main.optometry(morning, "6/12", "6/24", "+0.75", "+1.25", 17, 24);
            main.consult(morning, "Ocular hypertension, left eye", "H40.0", "LE", "Timolol 0.5% eye drops | 1 drop | Left eye | twice a day | 30 days",
                    false, "Repeat eye pressure today at the other branch", 7, null);
            main.bill(morning, both, true, "CONSULT_NEW", "TONOMETRY");
            main.checkout(morning);
            UUID afternoon = second.start(both, "REVIEW", "Eye pressure check");
            second.optometry(afternoon, "6/12", "6/24", "+0.75", "+1.25", 16, 22);
            return count + 1;
        });
    }

    /** One branch with its sample staff. */
    private final class Desk {
        final String tenantCode;
        final UUID centre;
        final Actor reception;
        final Actor optometrist;
        final Actor doctor;
        final Map<String, UUID> tariff;

        Desk(String tenantCode, String code) {
            this.tenantCode = tenantCode;
            String k = "." + code.toLowerCase(java.util.Locale.ROOT);
            centre = jdbc.sql("select id from org.centre where code = :c").param("c", code).query(UUID.class).single();
            reception = actor("reception" + k);
            optometrist = actor("optometrist" + k);
            doctor = actor("doctor" + k);
            tariff = billing.tariff(reception, centre, false).stream()
                    .collect(Collectors.toMap(BillingModels.TariffItemView::code, BillingModels.TariffItemView::id));
        }

        int day() {
            List<UUID> p = new ArrayList<>();
            for (String[] x : PEOPLE) {
                p.add(register(x[0], x[1], x[2], x[3]));
            }
            // 1. Glasses: paid and gone home; review in a week, not booked yet
            UUID v1 = start(p.get(0), "NEW", "Headache when reading");
            optometry(v1, "6/12", "6/9", "-1.25", "-0.75", 14, 15);
            consult(v1, "Myopia, both eyes", "H52.1", "BE", "Carboxymethylcellulose 0.5% eye drops | 1 drop | Both eyes | four times a day | 30 days",
                    true, "Wear glasses for distance", 7, null);
            bill(v1, p.get(0), true, "REGISTRATION", "CONSULT_NEW", "REFRACTION");
            checkout(v1);
            // 2. At checkout with an open bill
            UUID v2 = start(p.get(1), "NEW", "Family history of glaucoma");
            optometry(v2, "6/9", "6/9", "+0.50", "+0.50", 26, 24);
            consult(v2, "Primary open-angle glaucoma, both eyes", "H40.1", "BE", "Timolol 0.5% eye drops | 1 drop | Both eyes | twice a day | 42 days",
                    false, "Do not stop the drops without advice", 42, null);
            bill(v2, p.get(1), false, "REGISTRATION", "CONSULT_NEW", "TONOMETRY");
            // 3. Surgery advised, waiting for the counsellor
            UUID v3 = start(p.get(2), "NEW", "Dim vision, right eye");
            optometry(v3, "6/60", "6/12", "+1.00", "+0.75", 16, 15);
            consult(v3, "Immature senile cataract, right eye", "H25.1", "RE", null, false, "Cataract surgery advised", null,
                    "Phacoemulsification with foldable IOL");
            // 4. Waiting for the doctor  5. waiting for optometry  6. expected this evening  7. booked tomorrow
            optometry(start(p.get(3), "NEW", "Itching in both eyes"), "6/6", "6/6", null, null, 13, 13);
            start(p.get(4), "REVIEW", "Spectacle check");
            var today = BusinessTime.today();
            visits.book(reception, centre, new EyeModels.BookAppointment(p.get(5), today, LocalTime.of(18, 0), "NEW", "PHONE", doctor.personId(), "Watering eye"));
            visits.book(reception, centre, new EyeModels.BookAppointment(p.get(6), today.plusDays(1), LocalTime.of(10, 0), "NEW", "ONLINE", doctor.personId(), null));
            return PEOPLE.length;
        }

        UUID register(String given, String family, String sex, String age) {
            return patients.register(reception, new PatientModels.RegisterPatient(centre, given, family, sex, null, Integer.parseInt(age),
                    "90000 00000", null, "Sample address", "Bengaluru", "Karnataka", "560040", null, null, null, null, true)).id();
        }

        UUID start(UUID patient, String type, String complaint) {
            return visits.startWalkIn(reception, centre, new EyeModels.StartVisit(patient, type, complaint, doctor.personId(), null)).id();
        }

        void optometry(UUID visit, String vaRe, String vaLe, String sphRe, String sphLe, int iopRe, int iopLe) {
            visits.saveOptometry(optometrist, visit, new EyeModels.SaveOptometry(vaRe, vaLe, null, null, "N6", "N6", dec(sphRe), null, null, null, "6/6",
                    dec(sphLe), null, null, null, "6/6", iopRe, iopLe, "NCT", "Normal", null, true, null));
        }

        void consult(UUID visit, String diagnosis, String code, String eye, String medicines, boolean glasses, String advice, Integer followUp,
                     String surgery) {
            visits.saveConsultation(doctor, visit, new EyeModels.SaveConsultation("No known drug allergies.", "Normal", "Normal", "Normal", "Normal",
                    diagnosis, code, eye, medicines, glasses, advice, followUp, surgery != null, surgery, surgery == null ? null : eye,
                    surgery == null ? null : "ROUTINE", true, null));
        }

        void bill(UUID visit, UUID patient, boolean paid, String... codes) {
            var lines = Arrays.stream(codes).map(tariff::get).filter(java.util.Objects::nonNull).map(id -> new BillingModels.LineInput(id, 1)).toList();
            if (lines.isEmpty()) {
                return; // the clinic's own price list has none of these codes yet
            }
            var bill = billing.createBill(reception, centre, new BillingModels.CreateBill(patient, visit, null, lines)).bill();
            if (paid) {
                billing.collect(reception, bill.id(), new BillingModels.CollectPayment("CASH", bill.netAmount(), null, bill.version()));
            }
        }

        void checkout(UUID visit) {
            visits.checkout(reception, visit, new EyeModels.Checkout("Test visit without a bill", visits.chart(reception, visit).visit().version()));
        }

        private BigDecimal dec(String s) {
            return s == null ? null : new BigDecimal(s);
        }

        private Actor actor(String key) {
            return jdbc.sql("""
                    select u.id, u.tenant_id, u.person_id, u.username, u.access_version from iam.user_account u
                    join workforce.person p on p.id = u.person_id where p.is_demo and u.status = 'ACTIVE'
                      and lower(p.email) = :e""").param("e", VijayaSetup.email(key, tenantCode))
                    .query((rs, i) -> new Actor(rs.getObject("id", UUID.class), rs.getObject("tenant_id", UUID.class),
                            rs.getObject("person_id", UUID.class), rs.getString("username"), rs.getInt("access_version"))).optional()
                    .orElseThrow(() -> new NotFoundException("The sample login '" + key + "' was changed or closed; the sample day needs it"));
        }
    }
}
