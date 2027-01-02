package in.coreeye.corevijaya.setup;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.billing.BillingService;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.org.OrgDirectory;
import in.coreeye.corevijaya.org.OrgModels;
import in.coreeye.corevijaya.org.OrgService;
import in.coreeye.corevijaya.setup.OpeningModels.ProblemView;
import in.coreeye.corevijaya.setup.OpeningModels.ReadyCheck;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Opening a branch: what is still missing, the problem list, and the second branch working like the first (ADR-0024). */
@Service
public class OpeningService {

    /** Jobs without which a day cannot run, and the roles that do them. */
    private static final Map<String, List<String>> NEEDED = new LinkedHashMap<>();

    static {
        NEEDED.put("Reception", List.of("VIJAYA_RECEPTION"));
        NEEDED.put("Optometrist", List.of("VIJAYA_OPTOMETRIST"));
        NEEDED.put("Doctor", List.of("VIJAYA_DOCTOR"));
        NEEDED.put("Accounts", List.of("VIJAYA_ACCOUNTS"));
        NEEDED.put("Manager or administrator", List.of("VIJAYA_MANAGER", "VIJAYA_ADMIN"));
    }

    /** Real people with an open login at the branch; in a sample-only organisation everybody is a test person. */
    private static final String STAFF = """
            from iam.role_assignment ra join iam.user_account u on u.id = ra.user_id join workforce.person p on p.id = u.person_id
            join iam.role r on r.id = ra.role_id
            where ra.kind = 'ACCESS' and ra.status = 'ACTIVE' and ra.scope_type = 'CENTRE' and u.status = 'ACTIVE' and (not p.is_demo or org.test_mode())
              and (ra.valid_to is null or ra.valid_to >= current_date)
            """;

    private final JdbcClient jdbc;
    private final AccessControl access;
    private final AuditLog audit;
    private final OrgDirectory directory;
    private final OrgService org;
    private final BillingService billing;
    private final ImportService imports;
    private final ChecklistService checklists;

    OpeningService(JdbcClient jdbc, AccessControl access, AuditLog audit, OrgDirectory directory, OrgService org, BillingService billing,
                   ImportService imports, ChecklistService checklists) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.directory = directory;
        this.org = org;
        this.billing = billing;
        this.imports = imports;
        this.checklists = checklists;
    }

    @Transactional(readOnly = true)
    public List<ReadyCheck> readiness(Actor actor, UUID centreId) {
        access.require(actor, Permission.ORG_GOLIVE_MANAGE, Scope.centre(centreId), "setup.opening.read", "centre", centreId.toString());
        OrgModels.CentreProfile p = org.centreProfile(actor, centreId);
        List<ReadyCheck> checks = new ArrayList<>();

        int prices = number("select count(*) from billing.tariff_item where centre_id = :c and status = 'ACTIVE'", centreId);
        int fees = number("select count(*) from billing.tariff_item where centre_id = :c and status = 'ACTIVE' and category = 'CONSULTATION' and price > 0", centreId);
        checks.add(check("PRICES", "Price list", prices == 0 ? "MISSING" : fees == 0 ? "LOOK" : "OK",
                prices == 0 ? "No price yet, so nobody can be billed" : prices + " prices" + (fees == 0 ? ", but no consultation fee" : ""), "/import"));

        List<String> without = NEEDED.entrySet().stream().filter(n -> jdbc.sql("select count(*) " + STAFF + " and ra.scope_id = :c and r.code in (:r)")
                .param("c", centreId).param("r", n.getValue()).query(Integer.class).single() == 0).map(Map.Entry::getKey).toList();
        checks.add(check("STAFF", "A login for every job", without.isEmpty() ? "OK" : "MISSING", without.isEmpty() ? "Every job has a person" : "Nobody yet for: " + String.join(", ", without), "/staff-access"));

        List<String> doctors = jdbc.sql("select distinct trim(p.given_name || ' ' || p.family_name) " + STAFF
                + " and ra.scope_id = :c and r.code = 'VIJAYA_DOCTOR' and coalesce(p.registration_no, '') = ''").param("c", centreId).query(String.class).list();
        checks.add(check("DOCTOR_REG", "Registration numbers of the doctors", doctors.isEmpty() ? "OK" : "MISSING",
                doctors.isEmpty() ? "Printed on every prescription" : "Missing for: " + String.join(", ", doctors), "/people"));

        List<String> details = new ArrayList<>();
        need(details, "address", p.addressLine1());
        need(details, "city", p.city());
        need(details, "PIN code", p.pincode());
        need(details, "phone", p.phone() == null ? p.mobile() : p.phone());
        checks.add(check("DETAILS", "Address and phone on the papers", details.isEmpty() ? "OK" : "MISSING",
                details.isEmpty() ? "Complete" : "Missing: " + String.join(", ", details), "/centres/" + centreId));
        checks.add(check("GST", "GST number", p.gstin() == null ? "LOOK" : "OK",
                p.gstin() == null ? "None entered. Right only if your accountant says the clinic is not registered" : p.gstin(), "/centres/" + centreId));

        var training = checklists.ofBranch(actor, centreId).stream().filter(t -> !t.username().startsWith("t")).toList();
        long ready = training.stream().filter(ChecklistModels.Training::trained).count();
        checks.add(check("TRAINING", "Training confirmed", training.isEmpty() || ready < training.size() ? "LOOK" : "OK", ready + " of " + training.size() + " people", "/training"));

        int old = number("select count(*) from patient.patient where registered_centre_id = :c and old_number is not null", centreId);
        checks.add(check("OLD_PATIENTS", "Old patients", old == 0 ? "LOOK" : "OK", old == 0 ? "None brought in. Fine if you register everybody new" : old + " with their old file number", "/import"));
        int stops = number("select count(*) from setup.problem where centre_id = :c and status = 'OPEN' and urgency = 'STOPS_WORK'", centreId);
        checks.add(check("PROBLEMS", "Problems that stop work", stops == 0 ? "OK" : "MISSING", stops == 0 ? "None open" : stops + " open", "/opening"));
        return checks;
    }

    // ---------------------------------------------------------------- problems

    /** Everybody at the branch sees the list, so nobody reports the same thing twice. */
    @Transactional(readOnly = true)
    public List<ProblemView> problems(Actor actor, UUID centreId) {
        access.require(actor, Permission.ORG_CENTRE_READ, Scope.centre(centreId), "setup.problem.list", "problem", null);
        return jdbc.sql(PROBLEM + " where b.centre_id = :c order by (b.status = 'OPEN') desc, array_position(array['STOPS_WORK','SLOWS_WORK','WISH'], b.urgency), b.reported_at desc limit 200")
                .param("c", centreId).query(ProblemView.class).list();
    }

    @Transactional
    public ProblemView report(Actor actor, UUID centreId, OpeningModels.ReportProblem cmd) {
        access.require(actor, Permission.ORG_CENTRE_READ, Scope.centre(centreId), "setup.problem.report", "problem", null);
        UUID id = jdbc.sql("insert into setup.problem (tenant_id, centre_id, title, details, urgency, reported_by) values (:t, :c, :title, :d, :u, :by) returning id")
                .param("t", actor.tenantId()).param("c", centreId).param("title", cmd.title().trim())
                .param("d", cmd.details() == null || cmd.details().isBlank() ? null : cmd.details().trim()).param("u", cmd.urgency()).param("by", actor.userId())
                .query(UUID.class).single();
        audit.record(AuditEntry.success(actor, "setup.problem.report", "problem", id, Scope.centre(centreId), Map.of("urgency", cmd.urgency())));
        return problem(id);
    }

    @Transactional
    public ProblemView close(Actor actor, UUID problemId, OpeningModels.CloseProblem cmd) {
        ProblemView p = problem(problemId);
        access.require(actor, Permission.ORG_GOLIVE_MANAGE, Scope.centre(p.centreId()), "setup.problem.close", "problem", problemId.toString());
        if (jdbc.sql("update setup.problem set status = 'CLOSED', answer = :a, closed_by = :by, closed_at = now() where id = :id and status = 'OPEN'")
                .param("a", cmd.answer().trim()).param("by", actor.userId()).param("id", problemId).update() == 0) {
            throw new RuleViolationException("setup.problem.closed", "This problem is closed already");
        }
        audit.record(AuditEntry.success(actor, "setup.problem.close", "problem", problemId, Scope.centre(p.centreId()), Map.of()));
        return problem(problemId);
    }

    private static final String PROBLEM = """
            select b.id, b.centre_id, b.title, b.details, b.urgency, b.status,
                   (select trim(p.given_name || ' ' || p.family_name) from iam.user_account u join workforce.person p on p.id = u.person_id where u.id = b.reported_by) as reported_by_name,
                   b.reported_at, b.answer,
                   (select trim(p.given_name || ' ' || p.family_name) from iam.user_account u join workforce.person p on p.id = u.person_id where u.id = b.closed_by) as closed_by_name,
                   b.closed_at
            from setup.problem b""";

    private ProblemView problem(UUID id) {
        return jdbc.sql(PROBLEM + " where b.id = :id").param("id", id).query(ProblemView.class).optional().orElseThrow(() -> new NotFoundException("Problem not found"));
    }

    // ---------------------------------------------------------------- the second branch

    /** Name, address, GST and staff belong to a branch and are never copied. Each price is a step of its own, as in an import. */
    public OpeningModels.CopiedSettings copySettings(Actor actor, UUID toId, OpeningModels.CopySettings cmd) {
        if (toId.equals(cmd.fromCentreId())) {
            throw new RuleViolationException("setup.copy.same", "Choose the other branch");
        }
        OrgModels.CentreProfile from = org.centreProfile(actor, cmd.fromCentreId());
        OrgModels.CentreProfile to = org.centreProfile(actor, toId);
        org.updateCentre(actor, toId, new OrgModels.UpdateCentre(to.name(), to.main(), to.addressLine1(), to.addressLine2(), to.landmark(), to.city(),
                to.state(), to.pincode(), to.phone(), to.mobile(), to.email(), to.timings(), to.gstin(), to.registrationNo(), from.paymentTiming(),
                to.printNote() == null ? from.printNote() : to.printNote(), from.deskPrints(), from.idleMinutes(), to.version()));
        org.updatePrintSettings(actor, toId, new OrgModels.PrintSettings(from.tokenPaper(), from.sheetPaper(), from.letterheadMm(), to.version() + 1));
        int saved = 0;
        int same = 0;
        List<String> problems = new ArrayList<>();
        if (cmd.prices()) {
            List<ImportModels.ImportRow> rows = new ArrayList<>();
            for (var t : billing.tariff(actor, cmd.fromCentreId(), false)) {
                Map<String, String> v = new LinkedHashMap<>();
                v.put("name", t.name());
                v.put("category", t.category());
                v.put("price", t.price().toPlainString());
                v.put("gst", t.gstRate().toPlainString());
                v.put("hsn", t.hsnSac());
                v.put("code", t.code());
                rows.add(new ImportModels.ImportRow(rows.size() + 1, v));
            }
            UUID batch = null;
            for (int i = 0; i < rows.size(); i += 500) {
                var done = imports.run(actor, new ImportModels.RunImport(ImportService.PRICES, List.of(toId), rows.subList(i, Math.min(rows.size(), i + 500)),
                        "Copied from " + from.name(), batch));
                batch = done.batchId();
                for (var r : done.rows()) {
                    switch (r.status()) {
                        case "NEW", "CHANGE" -> saved++;
                        case "ERROR" -> problems.add(r.label() + ": " + r.message());
                        default -> same++;
                    }
                }
            }
        }
        return new OpeningModels.CopiedSettings(saved, same, problems);
    }

    /** What only shows when two branches work as one clinic. */
    @Transactional(readOnly = true)
    public OpeningModels.BranchesTogether together(Actor actor) {
        Set<UUID> mine = access.centresWhere(actor, Permission.ORG_GOLIVE_MANAGE);
        if (mine.isEmpty()) {
            access.requireAnywhere(actor, Permission.ORG_GOLIVE_MANAGE, "setup.branches.read", "centre");
        }
        List<UUID> centres = List.copyOf(mine);
        int both = jdbc.sql("select count(*) from (select patient_id from eyecare.visit where centre_id in (:c) group by patient_id having count(distinct centre_id) > 1) x")
                .param("c", centres).query(Integer.class).single();
        int twice = jdbc.sql("""
                select count(*) from (select 1 from patient.patient where status = 'ACTIVE' and mobile is not null
                  group by lower(given_name), regexp_replace(mobile, '[^0-9]', '', 'g') having count(*) > 1) x""").query(Integer.class).single();
        Map<String, OpeningModels.SharedPerson> staff = new LinkedHashMap<>();
        jdbc.sql("select trim(p.given_name || ' ' || p.family_name) as name, u.username, r.name || ', ' || c.name as job "
                + STAFF.replace("join iam.role r on r.id = ra.role_id", "join iam.role r on r.id = ra.role_id join org.centre c on c.id = ra.scope_id")
                + " and ra.scope_id in (:c) order by 1, 3").param("c", centres)
                .query((rs, i) -> new String[] {rs.getString(1), rs.getString(2), rs.getString(3)}).list()
                .forEach(r -> staff.computeIfAbsent(r[1], k -> new OpeningModels.SharedPerson(r[0], r[1], new ArrayList<>())).jobs().add(r[2]));
        var clashes = jdbc.sql("""
                select distinct trim(p.given_name || ' ' || p.family_name) as doctor_name, a.appointment_date, a.slot_time as t1, ca.name as c1, b.slot_time as t2, cb.name as c2
                from eyecare.appointment a join eyecare.appointment b on b.consultant_person_id = a.consultant_person_id and b.appointment_date = a.appointment_date
                  and b.centre_id <> a.centre_id and a.slot_time <= b.slot_time and b.slot_time - a.slot_time < interval '1 hour' and (a.slot_time < b.slot_time or a.id < b.id)
                join org.centre ca on ca.id = a.centre_id join org.centre cb on cb.id = b.centre_id join workforce.person p on p.id = a.consultant_person_id
                where a.status = 'BOOKED' and b.status = 'BOOKED' and a.appointment_date >= current_date and a.centre_id in (:c) and b.centre_id in (:c)
                order by a.appointment_date, t1 limit 50
                """).param("c", centres).query((rs, i) -> new OpeningModels.BookingClash(rs.getString("doctor_name"), rs.getObject("appointment_date", LocalDate.class),
                        rs.getObject("t1", LocalTime.class), rs.getString("c1"), rs.getObject("t2", LocalTime.class), rs.getString("c2"))).list();
        return new OpeningModels.BranchesTogether(both, twice, staff.values().stream().filter(s -> s.jobs().size() > 1).toList(), clashes);
    }

    private int number(String sql, UUID centre) {
        return jdbc.sql(sql).param("c", centre).query(Integer.class).single();
    }

    private static ReadyCheck check(String code, String title, String state, String detail, String link) {
        return new ReadyCheck(code, title, state, detail, link);
    }

    private static void need(List<String> missing, String what, String value) {
        if (value == null || value.isBlank()) {
            missing.add(what);
        }
    }
}
