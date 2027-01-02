package in.coreeye.corevijaya.setup;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.billing.BillingModels;
import in.coreeye.corevijaya.billing.BillingService;
import in.coreeye.corevijaya.iam.IamModels;
import in.coreeye.corevijaya.iam.StaffAccessModels;
import in.coreeye.corevijaya.iam.StaffAccessService;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.DomainException;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.org.OrgDirectory;
import in.coreeye.corevijaya.patient.PatientModels;
import in.coreeye.corevijaya.patient.PatientService;
import in.coreeye.corevijaya.setup.ImportModels.ImportColumn;
import in.coreeye.corevijaya.setup.ImportModels.ImportRow;
import in.coreeye.corevijaya.setup.ImportModels.ImportRowResult;
import in.coreeye.corevijaya.setup.ImportModels.ImportTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Lists from Excel. The browser reads the file and sends rows; here every row is checked the same way before and while
 * saving. A row that is wrong never stops the others, and importing the same file again adds nothing twice.
 */
@Service
public class ImportService {

    static final String PRICES = "PRICES";
    static final String STAFF = "STAFF";
    static final String PATIENTS = "PATIENTS";
    private static final Set<String> CATEGORIES = Set.of("REGISTRATION", "CONSULTATION", "INVESTIGATION", "PROCEDURE", "SURGERY_PACKAGE", "OPTICAL", "PHARMACY", "OTHER");
    private static final Map<String, String> CATEGORY_WORDS = Map.of("TEST", "INVESTIGATION", "TESTS", "INVESTIGATION", "SCAN", "INVESTIGATION",
            "SURGERY", "SURGERY_PACKAGE", "PACKAGE", "SURGERY_PACKAGE", "FEE", "CONSULTATION", "MEDICINE", "PHARMACY", "GLASSES", "OPTICAL", "SPECTACLES", "OPTICAL");
    private static final List<DateTimeFormatter> DATES = List.of(DateTimeFormatter.ISO_LOCAL_DATE, day("d/M/uuuu"), day("d-M-uuuu"), day("d.M.uuuu"), day("d-MMM-uuuu"), day("d MMM uuuu"));

    static final List<ImportTemplate> TEMPLATES = List.of(
            new ImportTemplate(PRICES, "Price list", List.of(
                    column("name", "Name", true, "Consultation, new patient", "service", "item", "description", "particulars"),
                    column("category", "Category", false, "CONSULTATION", "type", "group"),
                    column("price", "Price", true, "600", "rate", "amount", "fee", "charges", "mrp"),
                    column("gst", "GST %", false, "0", "gst", "tax", "gst rate"),
                    column("hsn", "HSN/SAC", false, "9993", "hsn", "sac", "hsn code"),
                    column("code", "Code", false, "CONSULT_NEW", "item code"))),
            new ImportTemplate(STAFF, "Staff", List.of(
                    column("givenName", "First name", true, "Asha", "name", "given name", "staff name"),
                    column("familyName", "Last name", false, "Rao", "surname", "family name"),
                    column("job", "Job", true, "Reception", "role", "position", "designation"),
                    column("branch", "Branch", true, "VJN", "branches", "centre", "location"),
                    column("email", "Email", false, "asha@example.com", "e-mail", "mail"),
                    column("mobile", "Mobile", false, "9000000001", "phone", "contact"),
                    column("title", "Title", false, "Ms.", "salutation"),
                    column("registrationNo", "Registration no.", false, "", "registration number", "kmc no", "reg no"))),
            new ImportTemplate(PATIENTS, "Old patients", List.of(
                    column("oldNumber", "Old file number", false, "4521", "file no", "file number", "mrn", "uhid", "op no", "patient id", "mr no"),
                    column("name", "Full name", true, "Lakshmi Devi", "name", "patient name", "first name"),
                    column("familyName", "Last name", false, "", "surname", "family name"),
                    column("sex", "Sex", false, "F", "gender"),
                    column("birthDate", "Date of birth", false, "14/05/1961", "dob", "birth date"),
                    column("age", "Age", false, "62", "age (years)"),
                    column("seenOn", "Age written on", false, "02/03/2023", "registered on", "registration date", "first visit", "date"),
                    column("mobile", "Mobile", false, "9000000001", "phone", "mobile no", "contact"),
                    column("address", "Address", false, "12, 3rd Cross", "address line"),
                    column("city", "City", false, "Bengaluru", "town", "place"),
                    column("pincode", "PIN code", false, "560040", "pin", "postal code"),
                    column("guardian", "Guardian", false, "", "father", "husband", "care of", "c/o"))));

    private final JdbcClient jdbc;
    private final AccessControl access;
    private final AuditLog audit;
    private final OrgDirectory org;
    private final BillingService billing;
    private final StaffAccessService staff;
    private final PatientService patients;
    private final TransactionTemplate tx;

    ImportService(JdbcClient jdbc, AccessControl access, AuditLog audit, OrgDirectory org, BillingService billing, StaffAccessService staff,
                  PatientService patients, PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.org = org;
        this.billing = billing;
        this.staff = staff;
        this.patients = patients;
        this.tx = new TransactionTemplate(transactions);
    }

    public List<ImportTemplate> templates() {
        return TEMPLATES;
    }

    /** What the file would do. Nothing is saved. */
    public List<ImportRowResult> check(Actor actor, ImportModels.CheckImport cmd) {
        requireKind(actor, cmd.kind(), cmd.centreIds(), "setup.import.check");
        Context c = new Context(actor, cmd.centreIds(), null);
        return cmd.rows().stream().flatMap(r -> handle(c, cmd.kind(), r).stream()).toList();
    }

    /** Saves the rows that are right. Each row is one step of its own, so one refusal does not take the others back. */
    public ImportModels.ImportDone run(Actor actor, ImportModels.RunImport cmd) {
        requireKind(actor, cmd.kind(), cmd.centreIds(), "setup.import.run");
        UUID batch = cmd.batchId();
        if (batch == null) {
            batch = jdbc.sql("insert into setup.import_batch (tenant_id, kind, file_name, created_by) values (:t, :k, :f, :by) returning id")
                    .param("t", actor.tenantId()).param("k", cmd.kind()).param("f", cmd.fileName()).param("by", actor.userId()).query(UUID.class).single();
        } else if (jdbc.sql("select count(*) from setup.import_batch where id = :b and kind = :k and created_by = :by and undone_at is null")
                .param("b", batch).param("k", cmd.kind()).param("by", actor.userId()).query(Integer.class).single() == 0) {
            throw new NotFoundException("This import is not open any more. Start again with the file.");
        }
        Context c = new Context(actor, cmd.centreIds(), batch);
        List<ImportRowResult> results = cmd.rows().stream().flatMap(r -> handle(c, cmd.kind(), r).stream()).toList();
        record(AuditEntry.success(actor, "setup.import.run", "import_batch", batch, Scope.centre(cmd.centreIds().getFirst()), Map.of(
                "kind", cmd.kind(), "file", cmd.fileName(), "rows", cmd.rows().size(),
                "saved", results.stream().filter(r -> r.status().equals("NEW") || r.status().equals("CHANGE")).count())));
        return new ImportModels.ImportDone(batch, results, List.copyOf(c.logins));
    }

    public List<ImportModels.ImportBatchView> batches(Actor actor) {
        List<String> kinds = TEMPLATES.stream().map(ImportTemplate::kind).filter(k -> !allowedCentres(actor, k).isEmpty()).toList();
        if (kinds.isEmpty()) {
            access.requireAnywhere(actor, Permission.PATIENT_IMPORT, "setup.import.list", "import_batch");
        }
        return jdbc.sql("""
                select b.id, b.kind, b.file_name,
                       (select string_agg(distinct c.name, ', ') from setup.import_item i join org.centre c on c.id = i.centre_id where i.batch_id = b.id) as centre_names,
                       (select count(*) from setup.import_item i where i.batch_id = b.id and i.action = 'CREATED')::int as created,
                       (select count(*) from setup.import_item i where i.batch_id = b.id and i.action = 'CHANGED')::int as changed,
                       (select trim(p.given_name || ' ' || p.family_name) from iam.user_account u join workforce.person p on p.id = u.person_id where u.id = b.created_by) as by_name,
                       b.created_at,
                       (select trim(p.given_name || ' ' || p.family_name) from iam.user_account u join workforce.person p on p.id = u.person_id where u.id = b.undone_by) as undone_by_name,
                       b.undone_at
                from setup.import_batch b where b.kind in (:k) and exists (select 1 from setup.import_item i where i.batch_id = b.id) order by b.created_at desc limit 50
                """).param("k", kinds).query(ImportModels.ImportBatchView.class).list();
    }

    private record Item(UUID id, UUID centreId, String label, String action, UUID entityId, Integer afterVersion) {
    }

    /** Takes a file back: new prices are retired, changed prices return, new logins are closed, new patients are removed. */
    public ImportModels.ImportUndone undo(Actor actor, UUID batchId) {
        String kind = jdbc.sql("select kind from setup.import_batch where id = :b").param("b", batchId).query(String.class).optional()
                .orElseThrow(() -> new NotFoundException("Import not found"));
        List<UUID> centres = jdbc.sql("select distinct centre_id from setup.import_item where batch_id = :b").param("b", batchId).query(UUID.class).list();
        requireKind(actor, kind, centres, "setup.import.undo");
        List<String> kept = new ArrayList<>();
        int undone = 0;
        for (Item i : jdbc.sql("select id, centre_id, label, action, entity_id, after_version from setup.import_item where batch_id = :b and not undone order by id desc")
                .param("b", batchId).query((rs, n) -> new Item(rs.getObject("id", UUID.class), rs.getObject("centre_id", UUID.class), rs.getString("label"),
                        rs.getString("action"), rs.getObject("entity_id", UUID.class), rs.getObject("after_version", Integer.class))).list()) {
            try {
                tx.executeWithoutResult(s -> {
                    switch (kind) {
                        case PRICES -> undoPrice(actor, i.id(), i.centreId(), i.entityId(), i.action(), i.afterVersion());
                        case STAFF -> staff.setLogin(actor, i.entityId(), new StaffAccessModels.SetStaffLogin(false, "Import taken back"));
                        default -> patients.removeImported(actor, i.entityId());
                    }
                    jdbc.sql("update setup.import_item set undone = true where id = :i").param("i", i.id()).update();
                });
                undone++;
            } catch (DomainException e) {
                kept.add(i.label() + ": " + e.getMessage());
            }
        }
        if (kept.isEmpty()) {
            jdbc.sql("update setup.import_batch set undone_at = now(), undone_by = :by where id = :b").param("by", actor.userId()).param("b", batchId).update();
        }
        record(AuditEntry.success(actor, "setup.import.undo", "import_batch", batchId, centres.isEmpty() ? null : Scope.centre(centres.getFirst()),
                Map.of("kind", kind, "undone", undone, "kept", kept.size())));
        return new ImportModels.ImportUndone(undone, kept);
    }

    // ---------------------------------------------------------------- one row

    /** One file part: {@code batch} is empty while only checking. */
    private static final class Context {
        private final Actor actor;
        private final List<UUID> centres;
        private final UUID batch;
        private final Set<String> seen = new HashSet<>();
        private final List<ImportModels.ImportedLogin> logins = new ArrayList<>();
        private final Map<UUID, Map<String, BillingModels.TariffItemView>> tariffs = new HashMap<>();
        private StaffAccessModels.StaffAccess staff;

        private Context(Actor actor, List<UUID> centres, UUID batch) {
            this.actor = actor;
            this.centres = centres;
            this.batch = batch;
        }
    }

    private List<ImportRowResult> handle(Context c, String kind, ImportRow row) {
        String label = switch (kind) {
            case PRICES -> text(row, "name");
            case STAFF -> (text(row, "givenName") + " " + text(row, "familyName")).trim();
            default -> (text(row, "name") + " " + text(row, "familyName") + " " + text(row, "oldNumber")).trim();
        };
        try {
            return switch (kind) {
                case PRICES -> c.centres.stream().map(centre -> price(c, row, centre, label)).toList();
                case STAFF -> List.of(staff(c, row, label));
                default -> List.of(patient(c, row, label));
            };
        } catch (DomainException e) {
            return List.of(new ImportRowResult(row.line(), label.isEmpty() ? "(empty)" : label, "ERROR", e.getMessage()));
        }
    }

    private void item(Context c, UUID centre, int line, String label, String action, UUID entity, UUID priceBefore, Integer afterVersion) {
        jdbc.sql("""
                insert into setup.import_item (tenant_id, batch_id, centre_id, line, label, action, entity_id, before_data, after_version)
                values (:t, :b, :c, :line, :label, :action, :e, (select to_jsonb(i) from billing.tariff_item i where i.id = :p), :v)
                """).param("t", c.actor.tenantId()).param("b", c.batch).param("c", centre).param("line", line).param("label", label)
                .param("action", action).param("e", entity).param("p", priceBefore, java.sql.Types.OTHER).param("v", afterVersion).update();
    }

    // ---- prices

    private ImportRowResult price(Context c, ImportRow row, UUID centre, String label) {
        String name = need(row, "name", "Name");
        BigDecimal price = number(need(row, "price", "Price"), "Price");
        if (price.signum() < 0 || price.compareTo(new BigDecimal("9999999")) > 0 || name.length() > 200) {
            throw wrong("The price must be between 0 and 99,99,999, and the name at most 200 letters");
        }
        BigDecimal gst = text(row, "gst").isEmpty() ? BigDecimal.ZERO : number(text(row, "gst").replace("%", ""), "GST %");
        if (gst.signum() > 0 && gst.compareTo(BigDecimal.ONE) < 0) {
            gst = gst.movePointRight(2); // Excel keeps 18% as 0.18
        }
        String code = text(row, "code").isEmpty() ? codeOf(name) : codeOf(text(row, "code"));
        String hsn = blank(text(row, "hsn").replaceAll("\\.0$", ""));
        if (hsn != null && !hsn.matches("[0-9]{4,8}")) {
            throw wrong("HSN/SAC has 4 to 8 digits");
        }
        if (!c.seen.add(centre + "/" + code)) {
            throw wrong("The code " + code + " is in the file twice");
        }
        var known = c.tariffs.computeIfAbsent(centre, k -> billing.tariff(c.actor, k, true).stream()
                .collect(Collectors.toMap(BillingModels.TariffItemView::code, t -> t))).get(code);
        String category = category(text(row, "category"), known);
        String at = c.centres.size() > 1 ? " at " + org.centre(centre).map(OrgDirectory.CentreRef::name).orElse("") : "";
        if (known == null) {
            if (c.batch != null) {
                var create = new BillingModels.CreateTariffItem(code, name, category, price, gst, hsn);
                tx.executeWithoutResult(s -> {
                    var made = billing.createTariffItem(c.actor, centre, create);
                    item(c, centre, row.line(), label, "CREATED", made.id(), null, made.version());
                });
            } else {
                gstRate(gst);
            }
            return new ImportRowResult(row.line(), label + at, "NEW", code);
        }
        gstRate(gst);
        // An empty cell keeps what is there.
        BigDecimal newGst = text(row, "gst").isEmpty() ? known.gstRate() : gst;
        String newHsn = hsn == null ? known.hsnSac() : hsn;
        if (known.price().compareTo(price) == 0 && known.name().equals(name) && known.gstRate().compareTo(newGst) == 0
                && java.util.Objects.equals(known.hsnSac(), newHsn) && "ACTIVE".equals(known.status())) {
            return new ImportRowResult(row.line(), label + at, "SAME", null);
        }
        if (c.batch != null) {
            tx.executeWithoutResult(s -> {
                item(c, centre, row.line(), label, "CHANGED", known.id(), known.id(), known.version() + 1);
                billing.updateTariffItem(c.actor, centre, known.id(), new BillingModels.UpdateTariffItem(name, price, newGst, newHsn, "ACTIVE", known.version()));
            });
        }
        return new ImportRowResult(row.line(), label + at, "CHANGE", "Price now " + known.price().toPlainString() + ", new " + price.toPlainString());
    }

    private void undoPrice(Actor actor, UUID item, UUID centre, UUID tariff, String action, Integer afterVersion) {
        if (action.equals("CREATED")) {
            var now = billing.tariff(actor, centre, true).stream().filter(t -> t.id().equals(tariff)).findFirst().orElseThrow(() -> new NotFoundException("no longer there"));
            unchanged(now.version(), afterVersion);
            billing.updateTariffItem(actor, centre, tariff, new BillingModels.UpdateTariffItem(now.name(), now.price(), now.gstRate(), now.hsnSac(), "RETIRED", now.version()));
            return;
        }
        int version = jdbc.sql("select version from billing.tariff_item where id = :i").param("i", tariff).query(Integer.class).single();
        unchanged(version, afterVersion);
        var before = jdbc.sql("""
                select before_data->>'name' as name, (before_data->>'price')::numeric as price, (before_data->>'gst_rate')::numeric as gst_rate,
                       before_data->>'hsn_sac' as hsn_sac, before_data->>'status' as status, :v as expected_version from setup.import_item where id = :i
                """).param("v", version).param("i", item).query(BillingModels.UpdateTariffItem.class).single();
        billing.updateTariffItem(actor, centre, tariff, before);
    }

    private static void unchanged(int now, Integer then) {
        if (then == null || now != then) {
            throw wrong("changed again since the import, so it stays");
        }
    }

    private static String category(String given, BillingModels.TariffItemView known) {
        String c = given.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]+", "_").replaceAll("^_|_$", "");
        if (c.isEmpty()) {
            return known == null ? "OTHER" : known.category();
        }
        c = CATEGORY_WORDS.getOrDefault(c, c);
        if (!CATEGORIES.contains(c)) {
            throw wrong("Unknown category \"" + given + "\". Use one of: " + CATEGORIES.stream().sorted().collect(Collectors.joining(", ")));
        }
        return c;
    }

    private static void gstRate(BigDecimal gst) {
        if (Arrays.stream(new int[] {0, 5, 12, 18, 28}).noneMatch(r -> gst.compareTo(BigDecimal.valueOf(r)) == 0)) {
            throw wrong("GST rate must be 0, 5, 12, 18 or 28 per cent");
        }
    }

    static String codeOf(String name) {
        String code = name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
        if (code.isEmpty()) {
            throw wrong("Write a code with English letters in the column Code");
        }
        if (!Character.isLetter(code.charAt(0)) || code.length() < 2) {
            code = "P_" + code;
        }
        return code.length() <= 40 ? code : code.substring(0, 31) + "_" + String.format("%08X", name.hashCode());
    }

    // ---- staff

    private ImportRowResult staff(Context c, ImportRow row, String label) {
        String given = need(row, "givenName", "First name");
        String family = text(row, "familyName");
        if (family.isEmpty() && given.contains(" ")) {
            family = given.substring(given.lastIndexOf(' ') + 1);
            given = given.substring(0, given.lastIndexOf(' '));
        }
        if (family.isEmpty()) {
            family = given; // a single name is common; the record needs both
        }
        if (c.staff == null) {
            c.staff = staff.overview(c.actor);
        }
        String job = need(row, "job", "Job");
        var role = c.staff.roles().stream().filter(r -> same(r.name(), job) || same(r.code(), job)).findFirst()
                .or(() -> c.staff.roles().stream().filter(r -> sameJob(r.name(), job)).findFirst())
                .orElseThrow(() -> wrong("You cannot give the job \"" + job + "\". Jobs: " + c.staff.roles().stream().map(StaffAccessModels.GivableRole::name).collect(Collectors.joining(", "))));
        String branchText = need(row, "branch", "Branch");
        List<StaffAccessModels.Branch> at = same(branchText, "both") || same(branchText, "all") ? c.staff.branches()
                : Arrays.stream(branchText.split("[,;/+&]| and ")).map(String::trim).filter(b -> !b.isEmpty()).map(b -> c.staff.branches().stream()
                        .filter(x -> same(x.code(), b) || same(x.name(), b) || key(x.name()).endsWith(key(b)) && key(b).length() >= 5).findFirst()
                        .orElseThrow(() -> wrong("Unknown branch \"" + b + "\". Use: " + c.staff.branches().stream().map(StaffAccessModels.Branch::code).collect(Collectors.joining(", ")) + " or both"))).distinct().toList();
        String hint = null;
        String email = text(row, "email").toLowerCase(Locale.ROOT);
        if (email.isEmpty()) {
            email = key(given) + "." + key(family) + "." + Integer.toHexString(Math.abs((label + text(row, "mobile")).hashCode())) + "@no-email.invalid";
            hint = "No email given; a placeholder is used and can be changed later";
        } else if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || email.length() > 200) {
            throw wrong("The email address is not right");
        }
        if (!c.seen.add(email)) {
            throw wrong("This email is in the file twice. One person gets one login: write all branches in one row");
        }
        if (jdbc.sql("select count(*) from workforce.person where lower(email) = :e").param("e", email).query(Integer.class).single() > 0) {
            return new ImportRowResult(row.line(), label, "SKIP", "A staff record with this email is already here");
        }
        String mobile = text(row, "mobile").replaceAll("\\.0$", "");
        if (!mobile.isEmpty() && !mobile.matches("[0-9+() /-]{6,40}")) {
            throw wrong("The mobile number is not right");
        }
        String where = at.stream().map(StaffAccessModels.Branch::code).collect(Collectors.joining(", "));
        for (var b : at) {
            if (!role.centreIds().contains(b.centreId())) {
                throw wrong("You cannot give " + role.name() + " at " + b.name());
            }
        }
        if (role.code().equals("VIJAYA_DOCTOR") && text(row, "registrationNo").isEmpty()) {
            hint = "Registration number missing; prescriptions need it. Add it later in Staff";
        }
        if (c.batch != null) {
            var cmd = new StaffAccessModels.AddStaff(blank(text(row, "title")), given, family, email, mobile, blank(text(row, "registrationNo")),
                    at.stream().map(b -> new StaffAccessModels.StaffGrantRequest(role.roleId(), b.centreId(), null)).toList(), null);
            IamModels.UserCreated made = staff.addStaff(c.actor, cmd);
            item(c, at.getFirst().centreId(), row.line(), label, "CREATED", made.user().id(), null, null);
            c.logins.add(new ImportModels.ImportedLogin(made.user().personName(), made.user().username(), made.temporaryPassword()));
        }
        return new ImportRowResult(row.line(), label, "NEW", role.name() + " at " + where + (hint == null ? "" : ". " + hint));
    }

    // ---- patients

    private ImportRowResult patient(Context c, ImportRow row, String label) {
        if (c.centres.size() != 1) {
            throw wrong("Choose one branch for old patients");
        }
        String given = need(row, "name", "Full name").replaceAll("\\s+", " ");
        String family = text(row, "familyName");
        if (family.isEmpty() && given.contains(" ")) {
            family = given.substring(given.lastIndexOf(' ') + 1);
            given = given.substring(0, given.lastIndexOf(' '));
        }
        if (given.length() > 100 || family.length() > 100) {
            throw wrong("The name is longer than 100 letters");
        }
        List<String> hints = new ArrayList<>();
        String number = text(row, "oldNumber").replaceAll("\\.0$", "");
        if (number.length() > 40) {
            throw wrong("The old file number is longer than 40 characters");
        }
        if (!number.isEmpty() && !c.seen.add(number.toUpperCase(Locale.ROOT))) {
            throw wrong("The old file number is in the file twice");
        }
        String mobile = text(row, "mobile").replaceAll("\\.0$", "").replaceAll("[^0-9]", "").replaceFirst("^(0|91)(?=[0-9]{10}$)", "");
        if (!mobile.isEmpty() && !mobile.matches("[0-9]{7,15}")) {
            hints.add("mobile number left out, it is not right");
            mobile = "";
        }
        String pin = text(row, "pincode").replaceAll("\\.0$", "").replace(" ", "");
        if (!pin.isEmpty() && !pin.matches("[0-9]{6}")) {
            hints.add("PIN code left out");
            pin = "";
        }
        LocalDate birth = text(row, "birthDate").isEmpty() ? null : date(text(row, "birthDate"), "Date of birth");
        boolean estimated = false;
        if (birth == null && !text(row, "age").isEmpty()) {
            int age = number(text(row, "age").replaceAll("[^0-9.]", ""), "Age").intValue();
            if (age > 120) {
                throw wrong("Age is above 120");
            }
            LocalDate seen = text(row, "seenOn").isEmpty() ? LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")) : date(text(row, "seenOn"), "Age written on");
            birth = seen.minusYears(age);
            estimated = true;
        }
        if (birth == null && mobile.isEmpty()) {
            hints.add("no age and no mobile: hard to find again");
        }
        var old = new PatientModels.OldPatient(blank(number), given, family, sex(text(row, "sex")), birth, estimated, blank(mobile),
                shorten(text(row, "address"), 300), shorten(text(row, "city"), 100), blank(pin), shorten(text(row, "guardian"), 200));
        UUID centre = c.centres.getFirst();
        var known = patients.knownAs(c.actor, centre, old);
        if (known.isPresent()) {
            return new ImportRowResult(row.line(), label, "SKIP", "Already here: " + known.get());
        }
        String uhid = null;
        if (c.batch != null) {
            uhid = tx.execute(s -> {
                var made = patients.importOld(c.actor, centre, old);
                item(c, centre, row.line(), label, "CREATED", made.id(), null, null);
                return made.uhid();
            });
        }
        String hint = hints.isEmpty() ? null : String.join("; ", hints);
        return new ImportRowResult(row.line(), label, "NEW", uhid == null ? hint : uhid + (hint == null ? "" : ". " + hint));
    }

    private static String sex(String s) {
        return switch (s.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "")) {
            case "F", "FEMALE", "W", "WOMAN", "GIRL" -> "FEMALE";
            case "M", "MALE", "MAN", "BOY" -> "MALE";
            case "O", "OTHER", "T", "TRANSGENDER" -> "OTHER";
            default -> "UNKNOWN";
        };
    }

    // ---------------------------------------------------------------- rights and small helpers

    private void record(AuditEntry entry) {
        tx.executeWithoutResult(s -> audit.record(entry));
    }

    private void requireKind(Actor actor, String kind, List<UUID> centres, String action) {
        for (UUID centre : centres) {
            OrgDirectory.CentreRef c = org.centre(centre).orElseThrow(() -> new NotFoundException("Centre not found"));
            access.require(actor, permission(kind), Scope.centre(c.id()), action, "import_batch", null);
        }
    }

    private Set<UUID> allowedCentres(Actor actor, String kind) {
        return access.centresWhere(actor, permission(kind));
    }

    /** Which jobs a person may give is checked again for every row by the staff service. */
    private static Permission permission(String kind) {
        return switch (kind) {
            case PRICES -> Permission.BILLING_TARIFF_MANAGE;
            case STAFF -> Permission.IAM_ASSIGNMENT_REQUEST;
            default -> Permission.PATIENT_IMPORT;
        };
    }

    private static ImportColumn column(String key, String label, boolean required, String example, String... aliases) {
        return new ImportColumn(key, label, required, example, List.of(aliases));
    }

    private static DateTimeFormatter day(String pattern) {
        return DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
    }

    static LocalDate date(String s, String what) {
        for (DateTimeFormatter f : DATES) {
            try {
                LocalDate d = LocalDate.parse(s, f);
                if (d.getYear() < 1900 || d.isAfter(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")))) {
                    throw wrong(what + " " + s + " cannot be right");
                }
                return d;
            } catch (DateTimeParseException e) {
                // next pattern
            }
        }
        throw wrong(what + " \"" + s + "\" is not a date. Write day/month/year, for example 14/05/1961");
    }

    private static BigDecimal number(String s, String what) {
        try {
            return new BigDecimal(s.replaceAll("(?i)^(rs\\.?|inr|₹)|[, ]|/-$", ""));
        } catch (NumberFormatException e) {
            throw wrong(what + " \"" + s + "\" is not a number");
        }
    }

    private static String need(ImportRow row, String key, String label) {
        String v = text(row, key);
        if (v.isEmpty()) {
            throw wrong(label + " is missing");
        }
        return v;
    }

    private static String text(ImportRow row, String key) {
        String v = row.values().get(key);
        return v == null ? "" : v.trim();
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String shorten(String s, int max) {
        return s.isEmpty() ? null : s.length() <= max ? s : s.substring(0, max);
    }

    private static String key(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    /** Receptionist = Reception, Accountant = Accounts, Counsellor = Counselling, Manager = Branch manager. */
    private static boolean sameJob(String role, String job) {
        String r = key(role);
        String j = key(job);
        return j.length() >= 5 && (r.endsWith(j) || r.startsWith(j) || j.length() >= 7 && r.startsWith(j.substring(0, 7)));
    }

    private static boolean same(String a, String b) {
        return key(a).equals(key(b));
    }

    private static RuleViolationException wrong(String message) {
        return new RuleViolationException("setup.import.row", message);
    }
}
