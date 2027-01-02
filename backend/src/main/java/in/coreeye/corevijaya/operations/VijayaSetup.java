package in.coreeye.corevijaya.operations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

import in.coreeye.corevijaya.billing.BillingModels;
import in.coreeye.corevijaya.billing.BillingService;
import in.coreeye.corevijaya.iam.AssignmentService;
import in.coreeye.corevijaya.iam.BootstrapService;
import in.coreeye.corevijaya.iam.IamModels;
import in.coreeye.corevijaya.iam.RoleService;
import in.coreeye.corevijaya.iam.StaffAccessService;
import in.coreeye.corevijaya.iam.UserService;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.TenantContext;
import in.coreeye.corevijaya.org.OrgDirectory;
import in.coreeye.corevijaya.org.OrgModels;
import in.coreeye.corevijaya.org.OrgService;
import in.coreeye.corevijaya.org.TenantLicensing;
import in.coreeye.corevijaya.workforce.WorkforceModels;
import in.coreeye.corevijaya.workforce.WorkforceService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * The Vijaya Eye Clinic organisation (ADR-0017, docs/vijaya/PHASE-1.md): two Bengaluru branches,
 * their departments, positions, roles, price lists and SAMPLE logins. It is a separate tenant, so
 * the demonstration group is not touched. Everything goes through the normal services: one person
 * requests, another approves, all audited.
 *
 * <p>Safe to run again: it adds what is missing (for example a new branch in {@link #BRANCHES}) and
 * never restores a posting or access that somebody ended or revoked.
 */
@Component
class VijayaSetup {

    static final String TENANT_CODE = "vijaya";
    static final String TENANT_NAME = "Vijaya Eye Clinic";
    static final String CITY = "BLR";

    record Branch(String code, String name, boolean surgery) {
    }

    /** Vijayanagar is the main branch. Surgery is available at both; a branch that does not operate retires the department on screen. */
    static final List<Branch> BRANCHES = List.of(
            new Branch("VJN", "Vijaya Eye Clinic, Vijayanagar", true),
            new Branch("NDH", "Vijaya Eye Clinic, Nagadevanahalli", true));

    /** Department code, library name, category, name used at the branches. */
    static final String[][] DEPARTMENTS = {
            {"MANAGEMENT", "Management", "ADMINISTRATIVE", "Management"},
            {"RECEPTION", "Reception and front office", "ADMINISTRATIVE", "Reception"},
            {"OPTOMETRY", "Optometry", "CLINICAL", "Optometry"},
            {"OPHTHALMOLOGY", "Ophthalmology", "CLINICAL", "Doctor consultation"},
            {"COUNSELLING", "Counselling", "CLINICAL", "Counselling"},
            {"SURGERY_DAYCARE", "Surgery and day-care", "CLINICAL", "Operation theatre (OT)"},
            {"BILLING", "Billing and accounts", "ADMINISTRATIVE", "Accounts"},
    };

    /** Position code, title, category, department. */
    static final String[][] POSITIONS = {
            {"CLINIC_ADMIN", "Administrator", "MANAGEMENT", "MANAGEMENT"},
            {"BRANCH_MANAGER", "Branch manager", "MANAGEMENT", "MANAGEMENT"},
            {"RECEPTIONIST", "Receptionist", "ADMINISTRATIVE", "RECEPTION"},
            {"OPTOMETRIST", "Optometrist", "ALLIED_HEALTH", "OPTOMETRY"},
            {"DOCTOR", "Doctor (ophthalmologist)", "CLINICAL", "OPHTHALMOLOGY"},
            {"COUNSELLOR", "Counsellor", "ALLIED_HEALTH", "COUNSELLING"},
            {"OT_NURSE", "OT nurse", "NURSING", "SURGERY_DAYCARE"},
            {"ACCOUNTANT", "Accountant", "ADMINISTRATIVE", "BILLING"},
    };

    static final String DEVELOPER = "VIJAYA_DEVELOPER";
    static final String ADMIN = "VIJAYA_ADMIN";
    static final String MANAGER = "VIJAYA_MANAGER";

    record RoleSpec(String name, Set<String> permissions) {
    }

    static final Map<String, RoleSpec> ROLES = new LinkedHashMap<>();

    static {
        role(DEVELOPER, "Developer (full access)", Arrays.stream(Permission.values()).map(Permission::code).toArray(String[]::new));
        // Runs the branches and approves money. Medical notes are a separate role (CLINICAL_VIEW), given per person and branch.
        role(ADMIN, "Administrator",
                "org.structure.read", "org.centre.read", "org.centre.configure", "org.golive.manage",
                "workforce.read", "workforce.establish", "workforce.person.manage",
                "iam.user.manage", "iam.assignment.read", "iam.assignment.request", "iam.assignment.approve", "iam.assignment.revoke",
                "audit.read", "patient.read", "patient.register", "patient.merge", "patient.import", "opd.queue.read", "opd.appointment.manage", "opd.checkin",
                "billing.read", "billing.discount.approve", "billing.tariff.manage", "billing.report.read", "billing.dayclose.approve",
                "eye.surgery.list", "inventory.read", "inventory.store.manage", "inventory.adjust.approve", "inventory.purchase.approve",
                "insurance.read", "messages.send");
        // No iam.user.manage (it would cover an administrator posted at the branch): managers add and close logins through the access levels below.
        role(MANAGER, "Branch manager",
                "org.centre.read", "org.golive.manage", "workforce.read", "iam.assignment.read", "iam.assignment.request",
                "patient.read", "patient.register", "patient.merge", "opd.queue.read", "opd.appointment.manage", "opd.checkin",
                "billing.read", "billing.discount.approve", "billing.report.read", "eye.surgery.list",
                "inventory.read", "inventory.adjust.approve", "inventory.purchase.approve", "insurance.read", "messages.send");
        role("VIJAYA_RECEPTION", "Reception",
                "org.centre.read", "patient.read", "patient.register", "opd.queue.read", "opd.appointment.manage", "opd.checkin",
                "billing.read", "billing.charge", "billing.collect", "messages.send");
        role("VIJAYA_OPTOMETRIST", "Optometrist",
                "org.centre.read", "patient.read", "opd.queue.read", "eye.clinical.read", "eye.optometry.record");
        role("VIJAYA_DOCTOR", "Doctor",
                "org.centre.read", "patient.read", "opd.queue.read", "eye.clinical.read", "eye.optometry.record",
                "eye.consultation.record", "eye.surgery.prepare", "eye.surgery.operate",
                // Work only while the module is switched on (ADR-0025).
                "pharmacy.prescribe", "pharmacy.read", "lab.order", "lab.read", "radiology.order", "radiology.read");
        role("VIJAYA_COUNSELLOR", "Counselling",
                "org.centre.read", "patient.read", "patient.register", "opd.queue.read", "opd.appointment.manage", "eye.clinical.read",
                "eye.counselling.record", "eye.surgery.schedule", "billing.read", "insurance.read", "insurance.manage");
        role("VIJAYA_OT_NURSE", "OT nurse",
                "org.centre.read", "patient.read", "opd.queue.read", "eye.clinical.read", "eye.surgery.prepare");
        role("VIJAYA_ACCOUNTS", "Accounts",
                "org.centre.read", "billing.read", "billing.charge", "billing.collect", "billing.report.read", "billing.dayclose.submit",
                "insurance.read", "insurance.manage");
    }

    /** Optional, for an administrator or manager who should also read medical notes. Only the developer or owner can give it. */
    static final String CLINICAL_VIEW = "VIJAYA_CLINICAL_VIEW";

    static {
        role(CLINICAL_VIEW, "Medical notes (view only)", "org.centre.read", "patient.read", "opd.queue.read", "eye.clinical.read");
    }

    private static void role(String code, String name, String... permissions) {
        ROLES.put(code, new RoleSpec(name, Set.of(permissions)));
    }

    /** Access levels: which role gives which others, at the giver's own branches, in one step (ADR-0019). */
    static final List<String> MANAGER_MAY_GIVE = List.of("VIJAYA_RECEPTION", "VIJAYA_OPTOMETRIST", "VIJAYA_COUNSELLOR");
    static final List<String> ADMIN_MAY_GIVE = ROLES.keySet().stream().filter(r -> !Set.of(DEVELOPER, ADMIN, CLINICAL_VIEW).contains(r)).toList();

    static final List<String> OWNER_MAY_GIVE = ROLES.keySet().stream().filter(r -> !r.equals(DEVELOPER)).toList();

    /** The position a person holds while the role is switched on at a branch. */
    static final Map<String, String> POSITION_OF_ROLE = Map.of(ADMIN, "CLINIC_ADMIN", MANAGER, "BRANCH_MANAGER", "VIJAYA_RECEPTION", "RECEPTIONIST",
            "VIJAYA_OPTOMETRIST", "OPTOMETRIST", "VIJAYA_DOCTOR", "DOCTOR", "VIJAYA_COUNSELLOR", "COUNSELLOR", "VIJAYA_OT_NURSE", "OT_NURSE",
            "VIJAYA_ACCOUNTS", "ACCOUNTANT");

    /** One job of an optional module: role, its name, position code and title, and what it may do. */
    record ModuleRole(String role, String name, String position, String title, String category, List<String> permissions) {
    }

    /** An optional module: what is licensed, and the department, jobs and store that come with it. */
    record Module(List<String> licences, String department, String departmentName, String departmentCategory, List<ModuleRole> roles, String[] store) {
    }

    static final String LISTS = "VIJAYA_LISTS";
    static final Map<String, Module> MODULES = new LinkedHashMap<>();

    static {
        MODULES.put("pharmacy", new Module(List.of("INVENTORY", "PHARMACY"), "PHARMACY", "Pharmacy", "CLINICAL_SUPPORT", List.of(
                new ModuleRole("VIJAYA_PHARMACY", "Pharmacy", "PHARMACIST", "Pharmacist", "ALLIED_HEALTH", List.of("org.centre.read", "patient.read", "pharmacy.read",
                        "pharmacy.dispense", "pharmacy.return", "inventory.read", "inventory.receive", "inventory.adjust.request", "inventory.purchase.request",
                        "billing.read", "billing.collect"))), new String[] {"PHARM", "Pharmacy", "PHARMACY"}));
        MODULES.put("optical", new Module(List.of("INVENTORY", "OPTICAL"), "OPTICAL_RETAIL", "Optical shop", "CLINICAL_SUPPORT", List.of(
                new ModuleRole("VIJAYA_OPTICAL", "Optical shop", "OPTICAL_SALES_EXECUTIVE", "Optical sales executive", "ADMINISTRATIVE", List.of("org.centre.read", "patient.read",
                        "eye.clinical.read", "optical.read", "optical.order", "optical.deliver", "inventory.read", "inventory.receive", "inventory.adjust.request",
                        "inventory.purchase.request", "billing.read", "billing.collect"))), new String[] {"OPTICAL", "Optical shop", "OPTICAL"}));
        MODULES.put("optical-lab", new Module(List.of("INVENTORY", "OPTICAL_LAB"), "OPTICAL_MANUFACTURING", "Optical lab", "CLINICAL_SUPPORT", List.of(
                new ModuleRole("VIJAYA_OPTICAL_LAB", "Optical lab", "FITTING_TECHNICIAN", "Edging and fitting technician", "TECHNICAL",
                        List.of("org.centre.read", "opticallab.read", "opticallab.process", "inventory.read", "inventory.receive", "inventory.adjust.request", "inventory.purchase.request")),
                new ModuleRole("VIJAYA_OPTICAL_QC", "Optical lab quality check", "OPTICAL_QUALITY_INSPECTOR", "Optical quality inspector", "TECHNICAL",
                        List.of("org.centre.read", "opticallab.read", "opticallab.qc", "inventory.read"))), new String[] {"OPTLAB", "Optical lab", "OPTICAL_LAB"}));
        MODULES.put("laboratory", new Module(List.of("LABORATORY"), "LABORATORY", "Laboratory", "CLINICAL_SUPPORT", List.of(
                new ModuleRole("VIJAYA_LAB", "Laboratory", "LAB_TECHNICIAN", "Laboratory technician", "TECHNICAL",
                        List.of("org.centre.read", "patient.read", "lab.read", "lab.collect", "lab.process")),
                new ModuleRole("VIJAYA_LAB_APPROVAL", "Laboratory report approval", "PATHOLOGIST", "Consultant pathologist", "CLINICAL",
                        List.of("org.centre.read", "patient.read", "lab.read", "lab.validate"))), null));
        MODULES.put("imaging", new Module(List.of("RADIOLOGY"), "RADIOLOGY", "Imaging", "CLINICAL_SUPPORT", List.of(
                new ModuleRole("VIJAYA_IMAGING", "Imaging", "RADIOGRAPHER", "Radiographer", "TECHNICAL", List.of("org.centre.read", "patient.read", "radiology.read", "radiology.perform")),
                new ModuleRole("VIJAYA_IMAGING_REPORT", "Imaging reports", "RADIOLOGIST", "Consultant radiologist", "CLINICAL",
                        List.of("org.centre.read", "patient.read", "radiology.read", "radiology.report", "radiology.verify"))), null));
        MODULES.put("insurance", new Module(List.of("INSURANCE"), null, null, null, List.of(), null));
        MODULES.put("messages", new Module(List.of("MESSAGES"), null, null, null, List.of(), null));
    }

    /** A job at one branch: position code and role code. */
    record Job(String branch, String position, String role) {
    }

    /** Sample person. The family name says what the login is for; real names come at go-live. */
    record Sample(String key, String family, List<Job> jobs) {
    }

    static final List<Sample> SAMPLES = new ArrayList<>();

    static {
        sample("admin", "Administrator", new Job("VJN", "CLINIC_ADMIN", ADMIN), new Job("NDH", "CLINIC_ADMIN", ADMIN));
        for (Branch b : BRANCHES) {
            String place = b.name().substring(b.name().indexOf(", ") + 2);
            String k = "." + b.code().toLowerCase(Locale.ROOT);
            sample("manager" + k, "Manager " + place, new Job(b.code(), "BRANCH_MANAGER", MANAGER));
            sample("reception" + k, "Reception " + place, new Job(b.code(), "RECEPTIONIST", "VIJAYA_RECEPTION"));
            sample("optometrist" + k, "Optometrist " + place, new Job(b.code(), "OPTOMETRIST", "VIJAYA_OPTOMETRIST"));
            sample("doctor" + k, "Doctor " + place, new Job(b.code(), "DOCTOR", "VIJAYA_DOCTOR"));
            sample("counsellor" + k, "Counsellor " + place, new Job(b.code(), "COUNSELLOR", "VIJAYA_COUNSELLOR"));
            sample("accounts" + k, "Accounts " + place, new Job(b.code(), "ACCOUNTANT", "VIJAYA_ACCOUNTS"));
            if (b.surgery()) {
                sample("otnurse" + k, "OT nurse " + place, new Job(b.code(), "OT_NURSE", "VIJAYA_OT_NURSE"));
            }
        }
        // One login, more than one branch: the same job at both, and a different job at each.
        sample("doctor.both", "Doctor both branches", new Job("VJN", "DOCTOR", "VIJAYA_DOCTOR"), new Job("NDH", "DOCTOR", "VIJAYA_DOCTOR"));
        sample("mixed", "Reception and Accounts", new Job("VJN", "RECEPTIONIST", "VIJAYA_RECEPTION"), new Job("NDH", "ACCOUNTANT", "VIJAYA_ACCOUNTS"));
    }

    private static void sample(String key, String family, Job... jobs) {
        SAMPLES.add(new Sample(key, family, List.of(jobs)));
    }

    /** A real person of the live system; details can be changed later on the screens. */
    record Person(String givenName, String familyName, String email) {
    }

    /**
     * First people of the live system (ADR-0022). {@code standby} gives the second approval and is the way back in if the
     * owner is away. {@code samplePrices}: start from the sample price list instead of an empty one.
     */
    record Live(String companyName, Person owner, Person standby, Person developer, boolean samplePrices) {
    }

    record Summary(int branches, int departments, int positions, int roles, int newLogins) {
    }

    private final JdbcClient jdbc;
    private final OrgDirectory directory;
    private final BootstrapService bootstrap;
    private final TenantLicensing licensing;
    private final OrgService org;
    private final WorkforceService workforce;
    private final RoleService roles;
    private final AssignmentService assignments;
    private final UserService users;
    private final BillingService billing;
    private final StaffAccessService staffAccess;
    private final in.coreeye.corevijaya.inventory.InventoryService inventory;

    VijayaSetup(JdbcClient jdbc, OrgDirectory directory, BootstrapService bootstrap, TenantLicensing licensing, OrgService org,
                WorkforceService workforce, RoleService roles, AssignmentService assignments, UserService users, BillingService billing,
                StaffAccessService staffAccess, in.coreeye.corevijaya.inventory.InventoryService inventory) {
        this.inventory = inventory;
        this.staffAccess = staffAccess;
        this.jdbc = jdbc;
        this.directory = directory;
        this.bootstrap = bootstrap;
        this.licensing = licensing;
        this.org = org;
        this.workforce = workforce;
        this.roles = roles;
        this.assignments = assignments;
        this.users = users;
        this.billing = billing;
    }

    /** {@code logins} receives each new login as soon as it exists, so the caller can save it even if a later step fails. */
    Summary load(String tenantCode, List<CredentialsFile.Entry> logins) {
        UUID tenant = directory.tenantIdByCode(tenantCode).orElse(null);
        if (tenant == null) {
            // The two first administrators: the owner, and a standby who gives the second approval.
            BootstrapService.Result created = bootstrap.bootstrap(tenantCode, TENANT_NAME, true, List.of(
                    new BootstrapService.Administrator("Sample", "Owner", email("owner", tenantCode), null, null),
                    new BootstrapService.Administrator("Sample", "Standby approver", email("standby", tenantCode), null, null)));
            tenant = created.tenantId();
            String[] who = {"Owner: organisation, people and access; approves access", "Standby approver: second approval and recovery"};
            for (int i = 0; i < created.credentials().size(); i++) {
                logins.add(new CredentialsFile.Entry(created.credentials().get(i).username(), created.credentials().get(i).temporaryPassword(), who[i]));
            }
            // Other modules stay installed and are switched on later with: core-vijaya module
            licensing.setLicence(tenantCode, new TenantLicensing.LicenceChange("LIC-" + tenantCode.toUpperCase(Locale.ROOT), TENANT_NAME,
                    "CLINIC", LocalDate.now(), null, null, List.of("EYE_CARE", "BILLING"), "Phase 1: eye care and billing only"));
        }
        UUID id = tenant;
        return TenantContext.callAs(id, () -> {
            requireDemo(id, true, "Sample logins are created only in an organisation marked as sample data");
            return build(id, tenantCode, logins, null, true);
        });
    }

    /**
     * The same clinic for real work: no sample people, patients or prices. Run again after every update, it only adds what a
     * new version brings (roles, permissions, departments) and never touches people or what somebody edited.
     */
    Summary loadLive(String tenantCode, Live live, List<CredentialsFile.Entry> logins) {
        UUID tenant = directory.tenantIdByCode(tenantCode).orElse(null);
        if (tenant == null) {
            BootstrapService.Result created = bootstrap.bootstrap(tenantCode, TENANT_NAME, false, List.of(
                    new BootstrapService.Administrator(live.owner().givenName(), live.owner().familyName(), live.owner().email(), null, null),
                    new BootstrapService.Administrator(live.standby().givenName(), live.standby().familyName(), live.standby().email(), null, null)));
            tenant = created.tenantId();
            String[] who = {"Owner", "Second approver: keep this login safe for emergencies"};
            for (int i = 0; i < created.credentials().size(); i++) {
                logins.add(new CredentialsFile.Entry(created.credentials().get(i).username(), created.credentials().get(i).temporaryPassword(), who[i]));
            }
            licensing.setLicence(tenantCode, new TenantLicensing.LicenceChange("LIC-" + tenantCode.toUpperCase(Locale.ROOT), live.companyName(),
                    "CLINIC", LocalDate.now(), null, null, List.of("EYE_CARE", "BILLING"), "Live system: eye care and billing"));
        }
        UUID id = tenant;
        return TenantContext.callAs(id, () -> {
            requireDemo(id, false, "This installation still holds only sample data; change it with: core-vijaya one-system");
            return build(id, tenantCode, logins, live, false);
        });
    }

    /** Test logins (T10001 and up) for every job at both branches, in the same organisation as the real staff (ADR-0023). */
    Summary addTestStaff(String tenantCode, List<CredentialsFile.Entry> logins) {
        UUID id = directory.tenantIdByCode(tenantCode).orElseThrow(() -> new IllegalStateException("The organisation does not exist yet"));
        return TenantContext.callAs(id, () -> {
            requireDemo(id, false, "This organisation has its sample logins already");
            return build(id, tenantCode, logins, null, true);
        });
    }

    private boolean isDemo(UUID tenant) {
        return jdbc.sql("select is_demo from org.tenant where id = :t").param("t", tenant).query(Boolean.class).single();
    }

    private void requireDemo(UUID tenant, boolean demo, String message) {
        if (isDemo(tenant) != demo) {
            throw new IllegalStateException(message);
        }
    }

    private Summary build(UUID tenant, String tenantCode, List<CredentialsFile.Entry> logins, Live live, boolean testStaff) {
        List<UUID> first = jdbc.sql("select user_id from iam.role_assignment where via_bootstrap and kind = 'ACCESS' order by requested_at, id")
                .query(UUID.class).list();
        if (first.size() != 2) {
            throw new IllegalStateException("The organisation does not have its two first administrators");
        }
        Actor a = new Actor(first.get(0), tenant, null, "vijaya-setup (as owner)", 0);
        Actor b = new Actor(first.get(1), tenant, null, "vijaya-setup (as standby approver)", 0);

        // ---- places, company, departments
        UUID city = city(a);
        UUID company = org.legalEntities(a).stream().filter(l -> l.code().equals("VEC")).map(OrgModels.LegalEntityView::id).findFirst()
                .orElseGet(() -> org.createLegalEntity(a, new OrgModels.CreateLegalEntity("VEC",
                        live == null ? "Vijaya Eye Clinic (registered name to confirm)" : live.companyName())).id());
        Map<String, UUID> library = new HashMap<>();
        org.departments(a).forEach(d -> library.put(d.code(), d.id()));
        for (String[] d : DEPARTMENTS) {
            library.computeIfAbsent(d[0], k -> org.createDepartment(a, new OrgModels.CreateDepartment(d[0], d[1], d[2])).id());
        }
        Map<String, UUID> positions = new HashMap<>();
        workforce.positions(a).forEach(p -> positions.put(p.code(), p.id()));
        for (String[] p : POSITIONS) {
            positions.computeIfAbsent(p[0], k -> workforce.definePosition(a, new WorkforceModels.DefinePosition(p[0], p[1], p[2], null)).id());
        }

        // ---- branches, each with its departments and positions
        Map<String, UUID> centres = new HashMap<>();
        org.centres(a).forEach(c -> centres.put(c.code(), c.id()));
        Map<String, UUID> establishments = new HashMap<>();
        for (Branch branch : BRANCHES) {
            UUID centre = centres.computeIfAbsent(branch.code(), k -> org.createCentre(a,
                    new OrgModels.CreateCentre(city, company, branch.code(), branch.name(), "EYE_HOSPITAL", List.of())).id());
            for (String[] d : DEPARTMENTS) {
                if (!d[0].equals("SURGERY_DAYCARE") || branch.surgery()) {
                    UUID centreDepartment = centreDepartment(a, centre, library.get(d[0]), d[3]);
                    for (String[] p : POSITIONS) {
                        if (p[3].equals(d[0])) {
                            establishments.put(branch.code() + "/" + p[0], establishment(a, centre, centreDepartment, positions.get(p[0])));
                        }
                    }
                }
            }
        }

        org.shareClinicalHistory(a, true); // one patient, one history at both branches

        // ---- starting details of each branch, only while nobody has edited them (from the clinic's public website)
        for (Branch branch : BRANCHES) {
            OrgModels.CentreProfile p = org.centreProfile(a, centres.get(branch.code()));
            if (p.version() == 0) {
                boolean main = branch.code().equals("VJN");
                org.updateCentre(a, p.centreId(), new OrgModels.UpdateCentre(p.name(), main, main ? "#2, PV Plaza, 5th Main Road" : null,
                        main ? "MC Layout, Vijayanagar" : "Nagadevanahalli", main ? "Opposite Sarvajna Bus Stop, near Govindarajanagar Signal" : null,
                        "Bengaluru", "Karnataka", main ? "560040" : null, main ? "080-2336 0953" : null, main ? "+91 97393 02523" : null, null,
                        main ? "Mon to Sat, 9:00 am to 9:30 pm" : null, null, null,
                        "AFTER_CONSULTATION", null, false, 30, 0));
            }
        }

        // ---- roles: drafted by one, approved by the other. A role somebody edited on the screen is never changed here.
        Map<String, UUID> roleIds = new HashMap<>();
        roles.roles(a).forEach(r -> roleIds.put(r.code(), r.id()));
        ROLES.forEach((code, spec) -> {
            if (roleIds.containsKey(code)) {
                addNewPermissions(a, b, roleIds.get(code), spec);
            } else {
                roleIds.put(code, publish(a, b, code, spec));
            }
        });
        levels(a, roleIds);

        // ---- top-level access: the developer for the whole organisation, and the owner's view of the branches
        int before = logins.size();
        if (live != null && jdbc.sql("select exists(select 1 from iam.role_assignment where role_id = :r and status <> 'PENDING_APPROVAL')")
                .param("r", roleIds.get(DEVELOPER)).query(Boolean.class).single()) {
            return new Summary(BRANCHES.size(), DEPARTMENTS.length, POSITIONS.length, ROLES.size(), 0); // the people were set up before
        }
        if (testStaff && !isDemo(tenant)) {
            return sampleStaff(a, b, tenantCode, roleIds, establishments, centres, city, logins);
        }
        UUID developer = live == null ? login(a, "developer", "Developer", "Developer: full access to the whole organisation", tenantCode, logins)
                : login(a, live.developer(), false, "Developer: full access to the whole organisation", logins);
        give(a, b, developer, "ACCESS", roleIds.get(DEVELOPER), "TENANT", tenant, null, "Developer, full access (owner's decision, 1 January 2027)");
        give(a, b, developer, "AUTHORITY", null, "TENANT", tenant, null, "May give every role at every branch");
        Actor dev = actor(developer);
        give(b, dev, first.get(0), "ACCESS", roleIds.get(ADMIN), "TENANT", tenant, null, "Owner's view of every branch");

        if (live != null) {
            if (live.samplePrices()) {
                samplePrices(dev, centres);
            }
            return new Summary(BRANCHES.size(), DEPARTMENTS.length, POSITIONS.length, ROLES.size(), logins.size());
        }

        sampleStaff(a, b, tenantCode, roleIds, establishments, centres, city, logins);
        samplePrices(dev, centres);
        return new Summary(BRANCHES.size(), DEPARTMENTS.length, POSITIONS.length, ROLES.size(), logins.size() - before);
    }

    /** Who gives which role. Roles of optional modules: the developer, the owner and the administrator. */
    private void levels(Actor a, Map<String, UUID> roleIds) {
        Map<String, String> moduleRoles = new HashMap<>();
        MODULES.values().forEach(m -> m.roles().stream().filter(r -> roleIds.containsKey(r.role())).forEach(r -> moduleRoles.put(r.role(), r.position())));
        roleIds.forEach((code, role) -> {
            List<String> gives = new ArrayList<>(switch (code) {
                case BootstrapService.SYSTEM_ROLE_CODE, DEVELOPER -> OWNER_MAY_GIVE;
                case ADMIN -> ADMIN_MAY_GIVE;
                case MANAGER -> MANAGER_MAY_GIVE;
                default -> List.<String>of();
            });
            if (!gives.isEmpty() && !code.equals(MANAGER)) {
                gives.addAll(moduleRoles.keySet());
            }
            if (ROLES.containsKey(code) || moduleRoles.containsKey(code) || !gives.isEmpty()) {
                staffAccess.defineLevel(a, role, POSITION_OF_ROLE.getOrDefault(code, moduleRoles.get(code)), gives.stream().map(roleIds::get).collect(Collectors.toSet()));
            }
        });
    }

    /**
     * Switches an optional module on or off for the clinic (ADR-0025). On: the licence, the department, jobs and store at
     * every branch, and the roles to give. Off: nobody can use it; everything that was written stays and comes back with "on".
     */
    List<String> setModule(String tenantCode, String name, boolean on) {
        Module module = MODULES.get(name);
        if (module == null) {
            throw new IllegalArgumentException("Unknown module " + name + ". Modules: " + String.join(", ", MODULES.keySet()));
        }
        TenantLicensing.TenantSummary now = licensing.tenants().stream().filter(t -> t.code().equals(tenantCode)).findFirst()
                .orElseThrow(() -> new IllegalStateException("The organisation does not exist yet"));
        Set<String> licences = new TreeSet<>(now.modules());
        if (on) {
            licences.addAll(module.licences());
        } else {
            licences.removeAll(module.licences());
            // Stock stays on while another module still needs it.
            if (MODULES.values().stream().anyMatch(m -> m != module && m.licences().contains("INVENTORY") && licences.containsAll(
                    m.licences().stream().filter(l -> !l.equals("INVENTORY")).toList()))) {
                licences.add("INVENTORY");
            }
        }
        licensing.setLicence(tenantCode, new TenantLicensing.LicenceChange(now.licenceNo(), now.licenseeName(), now.plan(), now.validFrom(), now.validTo(),
                now.maxCentres(), List.copyOf(licences), "Module " + name + (on ? " switched on" : " switched off")));
        if (on && module.department() != null) {
            TenantContext.callAs(now.tenantId(), () -> {
                openModule(now.tenantId(), module);
                return null;
            });
        }
        return MODULES.entrySet().stream().filter(m -> licences.containsAll(m.getValue().licences())).map(Map.Entry::getKey).toList();
    }

    private void openModule(UUID tenant, Module module) {
        List<UUID> first = jdbc.sql("select user_id from iam.role_assignment where via_bootstrap and kind = 'ACCESS' order by requested_at, id").query(UUID.class).list();
        Actor a = new Actor(first.get(0), tenant, null, "vijaya-setup (as owner)", 0);
        Actor b = new Actor(first.get(1), tenant, null, "vijaya-setup (as standby approver)", 0);
        UUID department = org.departments(a).stream().filter(d -> d.code().equals(module.department())).map(OrgModels.DepartmentView::id).findFirst()
                .orElseGet(() -> org.createDepartment(a, new OrgModels.CreateDepartment(module.department(), module.departmentName(), module.departmentCategory())).id());
        Map<String, UUID> positions = new HashMap<>();
        workforce.positions(a).forEach(p -> positions.put(p.code(), p.id()));
        Map<String, UUID> roleIds = new HashMap<>();
        roles.roles(a).forEach(r -> roleIds.put(r.code(), r.id()));
        for (ModuleRole r : module.roles()) {
            positions.computeIfAbsent(r.position(), k -> workforce.definePosition(a, new WorkforceModels.DefinePosition(r.position(), r.title(), r.category(), null)).id());
            roleIds.computeIfAbsent(r.role(), k -> publish(a, b, r.role(), new RoleSpec(r.name(), Set.copyOf(r.permissions()))));
        }
        UUID lists = roleIds.computeIfAbsent(LISTS, k -> publish(a, b, LISTS, new RoleSpec("Item and test lists (whole organisation)",
                Set.of("inventory.item.manage", "lab.catalogue.manage", "radiology.catalogue.manage"))));
        levels(a, roleIds);
        Actor developer = jdbc.sql("""
                select ra.user_id from iam.role_assignment ra where ra.role_id = :r and ra.kind = 'ACCESS' and ra.status = 'ACTIVE' order by ra.requested_at limit 1""")
                .param("r", roleIds.get(DEVELOPER)).query(UUID.class).optional().map(this::actor).orElse(a);
        // The lists of medicines, frames and tests are one for both branches; the owner keeps them, like the developer.
        give(b, developer, first.get(0), "ACCESS", lists, "TENANT", tenant, null, "Keeps the item and test lists");
        for (Branch branch : BRANCHES) {
            UUID centre = org.centres(a).stream().filter(c -> c.code().equals(branch.code())).map(OrgModels.CentreView::id).findFirst().orElseThrow();
            UUID centreDepartment = centreDepartment(a, centre, department, module.departmentName());
            module.roles().forEach(r -> establishment(a, centre, centreDepartment, positions.get(r.position())));
            if (module.store() != null && inventory.stores(developer, centre).stream().noneMatch(s -> s.code().equals(module.store()[0]))) {
                inventory.createStore(developer, centre, new in.coreeye.corevijaya.inventory.InventoryModels.CreateStore(module.store()[0], module.store()[1], module.store()[2]));
            }
        }
    }

    private Summary sampleStaff(Actor a, Actor b, String tenantCode, Map<String, UUID> roleIds, Map<String, UUID> establishments,
                                Map<String, UUID> centres, UUID city, List<CredentialsFile.Entry> logins) {
        int before = logins.size();
        for (Sample s : SAMPLES) {
            String where = s.jobs().stream().map(j -> j.role().substring("VIJAYA_".length()).toLowerCase(Locale.ROOT).replace('_', ' ') + " at " + j.branch())
                    .collect(Collectors.joining(", "));
            UUID user = login(a, s.key(), s.family(), s.family() + ": " + where, tenantCode, logins);
            for (Job j : s.jobs()) {
                UUID posting;
                try {
                    posting = posting(a, user, establishments.get(j.branch() + "/" + j.position()));
                } catch (RuleViolationException closed) {
                    continue; // a real branch may have closed this position; its other test staff still work
                }
                UUID centre = centres.get(j.branch());
                give(a, b, user, "ACCESS", roleIds.get(j.role()), "CENTRE", centre, posting, s.family() + " (sample)");
            }
            if (s.key().equals("admin")) {
                endCityWideAccess(a, user, roleIds.get(ADMIN), city);
            }
        }
        return new Summary(BRANCHES.size(), DEPARTMENTS.length, POSITIONS.length, ROLES.size(), logins.size() - before);
    }

    /** Sample price list per branch; each branch then changes its own prices. */
    private void samplePrices(Actor dev, Map<String, UUID> centres) {
        for (Branch branch : BRANCHES) {
            UUID centre = centres.get(branch.code());
            Set<String> existing = billing.tariff(dev, centre, true).stream().map(BillingModels.TariffItemView::code).collect(Collectors.toSet());
            for (String[] t : ClinicSeed.TARIFF) {
                boolean wanted = !t[2].equals("OPTICAL") && (branch.surgery() || !t[2].equals("SURGERY_PACKAGE"));
                if (wanted && !existing.contains(t[0])) {
                    billing.createTariffItem(dev, centre, new BillingModels.CreateTariffItem(t[0], t[1], t[2], new BigDecimal(t[3]), BigDecimal.ZERO,
                            t[2].equals("OTHER") ? null : "9993"));
                }
            }
        }
    }

    static String email(String key, String tenantCode) {
        return key + "@" + tenantCode + ".sample.core-vijaya.invalid";
    }

    private UUID city(Actor a) {
        var levels = org.levels(a);
        UUID state = levels.stream().filter(l -> l.code().equals("STATE")).map(OrgModels.LevelView::id).findFirst()
                .orElseGet(() -> org.createLevel(a, new OrgModels.CreateLevel("STATE", "State", 1)).id());
        UUID cityLevel = levels.stream().filter(l -> l.code().equals("CITY")).map(OrgModels.LevelView::id).findFirst()
                .orElseGet(() -> org.createLevel(a, new OrgModels.CreateLevel("CITY", "City", 2)).id());
        var nodes = org.nodes(a);
        UUID karnataka = nodes.stream().filter(n -> n.code().equals("KA")).map(OrgModels.NodeView::id).findFirst()
                .orElseGet(() -> org.createNode(a, new OrgModels.CreateNode(state, null, "KA", "Karnataka")).id());
        return nodes.stream().filter(n -> n.code().equals(CITY)).map(OrgModels.NodeView::id).findFirst()
                .orElseGet(() -> org.createNode(a, new OrgModels.CreateNode(cityLevel, karnataka, CITY, "Bengaluru")).id());
    }

    private UUID centreDepartment(Actor a, UUID centre, UUID department, String localName) {
        return jdbc.sql("select id from org.centre_department where centre_id = :c and department_id = :d order by valid_to desc nulls first limit 1")
                .param("c", centre).param("d", department).query(UUID.class).optional()
                .orElseGet(() -> org.enableDepartment(a, centre, new OrgModels.EnableDepartment(department, localName, null)).id());
    }

    private UUID establishment(Actor a, UUID centre, UUID centreDepartment, UUID position) {
        return jdbc.sql("""
                select id from workforce.establishment where centre_id = :c and centre_department_id = :d and position_id = :p
                order by valid_to desc nulls first limit 1""")
                .param("c", centre).param("d", centreDepartment).param("p", position).query(UUID.class).optional()
                .orElseGet(() -> workforce.establish(a, centre, new WorkforceModels.Establish(position, centreDepartment, 5, null)).id());
    }

    private UUID publish(Actor a, Actor b, String code, RoleSpec spec) {
        IamModels.RoleDetail draft = roles.create(a, new IamModels.CreateRole(code, spec.name(), "Vijaya Eye Clinic role (docs/vijaya/PHASE-1.md)",
                new TreeSet<>(spec.permissions()), "Initial version"));
        IamModels.RoleVersionView v = draft.versions().getFirst();
        IamModels.RoleDetail submitted = roles.submit(a, v.id(), new IamModels.Decision("Ready for review", v.version()));
        roles.approve(b, v.id(), new IamModels.Decision("Reviewed", submitted.versions().getFirst().version()));
        return draft.role().id();
    }

    /** Phase 1 gave the sample administrator the whole city at once; each branch now has its own switch. */
    private void endCityWideAccess(Actor a, UUID user, UUID role, UUID city) {
        jdbc.sql("""
                select id, version from iam.role_assignment where user_id = :u and role_id = :r and kind = 'ACCESS' and status = 'ACTIVE'
                  and scope_type = 'ORG_NODE' and scope_id = :s""").param("u", user).param("r", role).param("s", city)
                .query((rs, i) -> Map.entry(rs.getObject("id", UUID.class), rs.getInt("version"))).list()
                .forEach(e -> assignments.revoke(a, e.getKey(), new IamModels.Revoke("Replaced by a switch per branch (Phase 3)", e.getValue())));
    }

    /** Permissions that came with a later version of the software, only for roles nobody has edited. */
    private void addNewPermissions(Actor a, Actor b, UUID role, RoleSpec spec) {
        boolean untouched = jdbc.sql("""
                select not exists(select 1 from iam.role_version where role_id = :r and coalesce(change_note, '') <> 'Initial version'
                                  and coalesce(change_note, '') not like 'Setup:%')""").param("r", role).query(Boolean.class).single();
        Set<String> now = new TreeSet<>(jdbc.sql("""
                select g.permission_code from iam.role_version v join iam.role_version_grant g on g.role_version_id = v.id
                where v.role_id = :r and v.status = 'PUBLISHED'""").param("r", role).query(String.class).list());
        Set<String> added = new TreeSet<>(spec.permissions());
        added.removeAll(now);
        if (!untouched || added.isEmpty()) {
            return;
        }
        now.addAll(added);
        IamModels.RoleVersionView draft = roles.draftVersion(a, role, new IamModels.DraftVersion(now, "Setup: adds " + String.join(", ", added)))
                .versions().stream().filter(v -> "DRAFT".equals(v.status())).findFirst().orElseThrow();
        IamModels.RoleVersionView submitted = roles.submit(a, draft.id(), new IamModels.Decision("New in this version", draft.version()))
                .versions().stream().filter(v -> v.id().equals(draft.id())).findFirst().orElseThrow();
        roles.approve(b, draft.id(), new IamModels.Decision("Reviewed", submitted.version()));
    }

    private UUID login(Actor a, String key, String family, String description, String tenantCode, List<CredentialsFile.Entry> logins) {
        return login(a, new Person("Sample", family, email(key, tenantCode)), true, description, logins);
    }

    private UUID login(Actor a, Person who, boolean sample, String description, List<CredentialsFile.Entry> logins) {
        String email = who.email();
        UUID person = workforce.people(a).stream().filter(p -> email.equalsIgnoreCase(p.email())).map(WorkforceModels.PersonView::id).findFirst()
                .orElseGet(() -> workforce.createPerson(a, new WorkforceModels.CreatePerson(who.givenName(), who.familyName(), email), sample).id());
        return jdbc.sql("select id from iam.user_account where person_id = :p").param("p", person).query(UUID.class).optional().orElseGet(() -> {
            IamModels.UserCreated created = users.create(a, new IamModels.CreateUser(person, null));
            logins.add(new CredentialsFile.Entry(created.user().username(), created.temporaryPassword(), description));
            return created.user().id();
        });
    }

    private UUID posting(Actor a, UUID user, UUID establishment) {
        UUID person = jdbc.sql("select person_id from iam.user_account where id = :u").param("u", user).query(UUID.class).single();
        return jdbc.sql("select id from workforce.posting where person_id = :p and establishment_id = :e order by valid_to desc nulls first limit 1")
                .param("p", person).param("e", establishment).query(UUID.class).optional()
                .orElseGet(() -> workforce.addPosting(a, person, new WorkforceModels.AddPosting(establishment, new BigDecimal("0.50"), null, null)).id());
    }

    /** Requests and approves, unless this was ever given before: a revoked or ended access stays off. */
    private void give(Actor requester, Actor approver, UUID user, String kind, UUID role, String scopeType, UUID scope, UUID posting, String reason) {
        boolean known = jdbc.sql("""
                select exists(select 1 from iam.role_assignment where user_id = :u and kind = :k and role_id is not distinct from cast(:r as uuid)
                    and scope_type = :st and scope_id = :s and not via_bootstrap and status <> 'PENDING_APPROVAL')""")
                .param("u", user).param("k", kind).param("r", role).param("st", scopeType).param("s", scope).query(Boolean.class).single();
        if (known) {
            return;
        }
        IamModels.AssignmentView requested = assignments.request(requester, new IamModels.RequestAssignment(kind, user, role, scopeType, scope,
                posting, null, null, reason));
        assignments.approve(approver, requested.id(), new IamModels.Decision("Agreed access plan, Phase 1", requested.version()));
    }

    private Actor actor(UUID user) {
        return jdbc.sql("select id, tenant_id, person_id, username, access_version from iam.user_account where id = :u").param("u", user)
                .query((rs, i) -> new Actor(rs.getObject("id", UUID.class), rs.getObject("tenant_id", UUID.class),
                        rs.getObject("person_id", UUID.class), rs.getString("username"), rs.getInt("access_version"))).single();
    }
}
