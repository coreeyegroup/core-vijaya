package in.coreeye.corevijaya.workforce;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.ConflictException;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.org.DepartmentRetirementCheck;
import in.coreeye.corevijaya.org.OrgDirectory;
import in.coreeye.corevijaya.workforce.WorkforceModels.EstablishmentView;
import in.coreeye.corevijaya.workforce.WorkforceModels.PersonDetail;
import in.coreeye.corevijaya.workforce.WorkforceModels.PersonProfile;
import in.coreeye.corevijaya.workforce.WorkforceModels.PersonView;
import in.coreeye.corevijaya.workforce.WorkforceModels.PositionView;
import in.coreeye.corevijaya.workforce.WorkforceModels.PostingView;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkforceService implements WorkforceDirectory, DepartmentRetirementCheck {

    private static final String POSTING_SELECT = """
            select p.id, p.person_id, p.establishment_id, e.centre_id, c.name as centre_name, pd.title as position_title,
                   coalesce(cd.local_name, dd.name) as department_name, p.fte, p.valid_from, p.valid_to, p.version
            from workforce.posting p
            join workforce.establishment e on e.id = p.establishment_id
            join workforce.position_definition pd on pd.id = e.position_id
            join org.centre c on c.id = e.centre_id
            left join org.centre_department cd on cd.id = e.centre_department_id
            left join org.department_definition dd on dd.id = cd.department_id
            """;

    private final JdbcClient jdbc;
    private final AccessControl access;
    private final AuditLog audit;
    private final OrgDirectory org;
    private final List<LoginDetailsSync> logins;

    WorkforceService(JdbcClient jdbc, AccessControl access, AuditLog audit, OrgDirectory org, List<LoginDetailsSync> logins) {
        this.logins = logins;
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.org = org;
    }

    // ---------------------------------------------------------------- directory

    @Override
    public Optional<PersonRef> person(UUID personId) {
        return jdbc.sql("select id, tenant_id, employee_no, given_name, family_name, email, status from workforce.person where id = :id")
                .param("id", personId).query(PersonRef.class).optional();
    }

    @Override
    public Optional<PostingRef> posting(UUID postingId) {
        return jdbc.sql("""
                select p.id, p.person_id, e.centre_id, e.position_id, pd.title as position_title,
                       coalesce(cd.local_name, d.name) as department_name,
                       (p.valid_from <= current_date and (p.valid_to is null or p.valid_to >= current_date)) as active
                from workforce.posting p join workforce.establishment e on e.id = p.establishment_id
                join workforce.position_definition pd on pd.id = e.position_id
                left join org.centre_department cd on cd.id = e.centre_department_id
                left join org.department_definition d on d.id = cd.department_id where p.id = :id
                """).param("id", postingId).query(PostingRef.class).optional();
    }

    @Override
    public List<PostingRef> activePostings(UUID personId) {
        return jdbc.sql("""
                select p.id, p.person_id, e.centre_id, e.position_id, pd.title as position_title,
                       coalesce(cd.local_name, d.name) as department_name, true as active
                from workforce.posting p join workforce.establishment e on e.id = p.establishment_id
                join workforce.position_definition pd on pd.id = e.position_id
                left join org.centre_department cd on cd.id = e.centre_department_id
                left join org.department_definition d on d.id = cd.department_id
                where p.person_id = :id and p.valid_from <= current_date and (p.valid_to is null or p.valid_to >= current_date)
                """).param("id", personId).query(PostingRef.class).list();
    }

    @Override
    public List<StaffRef> staffAt(UUID centreId, String departmentCode) {
        return jdbc.sql("""
                select distinct pe.id as person_id, trim(pe.given_name || ' ' || pe.family_name) as name, pd.title as position_title,
                       d.code as department_code, coalesce(cd.local_name, d.name) as department_name
                from workforce.posting p join workforce.establishment e on e.id = p.establishment_id
                join workforce.position_definition pd on pd.id = e.position_id
                join workforce.person pe on pe.id = p.person_id and pe.status = 'ACTIVE'
                left join org.centre_department cd on cd.id = e.centre_department_id
                left join org.department_definition d on d.id = cd.department_id
                where e.centre_id = :c and p.valid_from <= current_date and (p.valid_to is null or p.valid_to >= current_date)
                  and (not pe.is_demo or org.test_mode())
                  and (cast(:dept as text) is null or d.code = :dept)
                order by name
                """).param("c", centreId).param("dept", departmentCode).query(StaffRef.class).list();
    }

    @Override
    public List<Blocker> blockers(UUID centreDepartmentId) {
        int establishments = jdbc.sql("""
                select count(*) from workforce.establishment
                where centre_department_id = :cd and (valid_to is null or valid_to >= current_date)
                """).param("cd", centreDepartmentId).query(Integer.class).single();
        int postings = jdbc.sql("""
                select count(*) from workforce.posting p join workforce.establishment e on e.id = p.establishment_id
                where e.centre_department_id = :cd and (p.valid_to is null or p.valid_to >= current_date)
                """).param("cd", centreDepartmentId).query(Integer.class).single();
        List<Blocker> list = new ArrayList<>();
        if (establishments > 0) {
            list.add(new Blocker("workforce", "open position establishment(s)", establishments));
        }
        if (postings > 0) {
            list.add(new Blocker("workforce", "current or future posting(s)", postings));
        }
        return list;
    }

    // ---------------------------------------------------------------- positions

    @Transactional
    public PositionView definePosition(Actor actor, WorkforceModels.DefinePosition cmd) {
        Scope scope = Scope.tenant(actor.tenantId());
        access.require(actor, Permission.WORKFORCE_POSITION_DEFINE, scope, "workforce.position.define", "position_definition", null);
        UUID id;
        try {
            id = jdbc.sql("""
                    insert into workforce.position_definition (tenant_id, code, title, category, grade)
                    values (:t, :code, :title, :category, :grade) returning id
                    """).param("t", actor.tenantId()).param("code", cmd.code()).param("title", cmd.title().trim())
                    .param("category", cmd.category()).param("grade", cmd.grade()).query(UUID.class).single();
        } catch (DuplicateKeyException e) {
            throw new ConflictException("duplicate", "A position with this code already exists");
        }
        audit.record(AuditEntry.success(actor, "workforce.position.define", "position_definition", id, scope,
                Map.of("code", cmd.code(), "title", cmd.title(), "category", cmd.category())));
        return positionRows().stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<PositionView> positions(Actor actor) {
        access.requireAnywhere(actor, Permission.WORKFORCE_READ, "workforce.position.list", "position_definition");
        return positionRows();
    }

    private List<PositionView> positionRows() {
        return jdbc.sql("select id, code, title, category, grade, status, version from workforce.position_definition order by title")
                .query(PositionView.class).list();
    }

    // ---------------------------------------------------------------- establishments

    @Transactional
    public EstablishmentView establish(Actor actor, UUID centreId, WorkforceModels.Establish cmd) {
        Scope scope = Scope.centre(centreId);
        access.require(actor, Permission.WORKFORCE_ESTABLISH, scope, "workforce.establish", "centre", centreId.toString());
        var centre = org.centre(centreId).orElseThrow(() -> new NotFoundException("Centre not found"));
        if (!"ACTIVE".equals(centre.status())) {
            throw new RuleViolationException("org.centre.retired", "The centre is retired");
        }
        boolean positionActive = jdbc.sql("select count(*) from workforce.position_definition where id = :id and status = 'ACTIVE'")
                .param("id", cmd.positionId()).query(Integer.class).single() == 1;
        if (!positionActive) {
            throw new NotFoundException("Position not found");
        }
        if (cmd.centreDepartmentId() != null) {
            // A position can only be established in a department that this centre has enabled.
            var cd = org.centreDepartment(cmd.centreDepartmentId())
                    .filter(d -> d.centreId().equals(centreId))
                    .orElseThrow(() -> new RuleViolationException("workforce.department-not-enabled",
                            "The department is not enabled at this centre"));
            if (!cd.open()) {
                throw new RuleViolationException("workforce.department-retired", "The department is retired at this centre");
            }
        }
        LocalDate from = cmd.validFrom() == null ? LocalDate.now() : cmd.validFrom();
        UUID id = jdbc.sql("""
                insert into workforce.establishment (tenant_id, position_id, centre_id, centre_department_id, approved_headcount, valid_from)
                values (:t, :p, :c, :cd, :n, :from) returning id
                """).param("t", actor.tenantId()).param("p", cmd.positionId()).param("c", centreId)
                .param("cd", cmd.centreDepartmentId()).param("n", cmd.approvedHeadcount()).param("from", from)
                .query(UUID.class).single();
        Map<String, Object> details = new HashMap<>();
        details.put("positionId", cmd.positionId().toString());
        details.put("centreDepartmentId", String.valueOf(cmd.centreDepartmentId()));
        details.put("approvedHeadcount", cmd.approvedHeadcount());
        audit.record(AuditEntry.success(actor, "workforce.establish", "establishment", id, scope, details));
        return establishmentRows(centreId).stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<EstablishmentView> establishments(Actor actor, UUID centreId) {
        access.require(actor, Permission.WORKFORCE_READ, Scope.centre(centreId), "workforce.establishment.list", "centre", centreId.toString());
        return establishmentRows(centreId);
    }

    private List<EstablishmentView> establishmentRows(UUID centreId) {
        return jdbc.sql("""
                select e.id, e.position_id, pd.code as position_code, pd.title as position_title, e.centre_id,
                       e.centre_department_id, coalesce(cd.local_name, dd.name) as department_name, e.approved_headcount,
                       (select count(*) from workforce.posting p where p.establishment_id = e.id
                          and (p.valid_to is null or p.valid_to >= current_date))::int as active_postings,
                       e.valid_from, e.valid_to, e.version
                from workforce.establishment e
                join workforce.position_definition pd on pd.id = e.position_id
                left join org.centre_department cd on cd.id = e.centre_department_id
                left join org.department_definition dd on dd.id = cd.department_id
                where e.centre_id = :c order by pd.title
                """).param("c", centreId).query(EstablishmentView.class).list();
    }

    /** Changes the approved headcount of an establishment; never below the people currently posted to it. */
    @Transactional
    public EstablishmentView changeHeadcount(Actor actor, UUID establishmentId, int headcount, String reason) {
        UUID centreId = jdbc.sql("select centre_id from workforce.establishment where id = :id for update")
                .param("id", establishmentId).query(UUID.class).optional()
                .orElseThrow(() -> new NotFoundException("Establishment not found"));
        Scope scope = Scope.centre(centreId);
        access.require(actor, Permission.WORKFORCE_ESTABLISH, scope, "workforce.establishment.headcount", "establishment",
                establishmentId.toString());
        if (headcount < 1 || headcount > 10000) {
            throw new RuleViolationException("workforce.headcount-range", "The approved headcount must be between 1 and 10000");
        }
        if (reason == null || reason.isBlank()) {
            throw new RuleViolationException("workforce.reason-required", "Give a reason for the change");
        }
        int filled = jdbc.sql("""
                select count(*) from workforce.posting where establishment_id = :e and (valid_to is null or valid_to >= current_date)
                """).param("e", establishmentId).query(Integer.class).single();
        if (headcount < filled) {
            throw new RuleViolationException("workforce.headcount-below-filled",
                    "The approved headcount cannot be less than the " + filled + " people posted now");
        }
        int before = jdbc.sql("select approved_headcount from workforce.establishment where id = :id")
                .param("id", establishmentId).query(Integer.class).single();
        jdbc.sql("update workforce.establishment set approved_headcount = :n, version = version + 1 where id = :id")
                .param("n", headcount).param("id", establishmentId).update();
        Map<String, Object> details = new HashMap<>();
        details.put("before", before);
        details.put("after", headcount);
        details.put("reason", reason);
        audit.record(AuditEntry.success(actor, "workforce.establishment.headcount", "establishment", establishmentId, scope, details));
        return establishmentRows(centreId).stream().filter(e -> e.id().equals(establishmentId)).findFirst().orElseThrow();
    }

    // ---------------------------------------------------------------- people and postings

    @Transactional
    public PersonView createPerson(Actor actor, WorkforceModels.CreatePerson cmd, boolean demo) {
        access.requireAnywhere(actor, Permission.WORKFORCE_PERSON_MANAGE, "workforce.person.create", "person");
        return insertPerson(actor.tenantId(), cmd, demo, actor);
    }

    /** Used by the bootstrap and demonstration loaders (they audit as the system). */
    public PersonView insertPerson(UUID tenantId, WorkforceModels.CreatePerson cmd, boolean demo, Actor actorOrNull) {
        UUID id;
        try {
            // A permanent employee number: the person's login id, unchanged when positions change.
            // Unique across tenants: the identity provider's realm is shared (V7).
            // E = real, T = test login (ADR-0023); the mark is set here and never changes.
            String employeeNo = jdbc.sql(demo ? "select 'T' || nextval('workforce.test_employee_no_seq')"
                    : "select 'E' || nextval('workforce.employee_no_seq')").query(String.class).single();
            id = jdbc.sql("""
                    insert into workforce.person (tenant_id, employee_no, given_name, family_name, email, is_demo, created_by)
                    values (:t, :no, :g, :f, :e, :demo, :by) returning id
                    """).param("t", tenantId).param("no", employeeNo).param("g", cmd.givenName().trim()).param("f", cmd.familyName().trim())
                    .param("e", cmd.email().trim()).param("demo", demo)
                    .param("by", actorOrNull == null ? null : actorOrNull.userId()).query(UUID.class).single();
        } catch (DuplicateKeyException e) {
            throw new ConflictException("duplicate", "A person with this email already exists");
        }
        Map<String, Object> details = Map.of("givenName", cmd.givenName(), "familyName", cmd.familyName(), "demo", demo);
        audit.record(actorOrNull == null
                ? AuditEntry.system(tenantId, "system", "workforce.person.create", "person", id, Scope.tenant(tenantId), details)
                : AuditEntry.success(actorOrNull, "workforce.person.create", "person", id, Scope.tenant(tenantId), details));
        return personRow(id);
    }

    @Transactional(readOnly = true)
    public List<PersonView> people(Actor actor) {
        if (access.holds(actor, Permission.WORKFORCE_READ, Scope.tenant(actor.tenantId()))) {
            return jdbc.sql("select id, employee_no, given_name, family_name, email, is_demo as demo, status, version from workforce.person order by family_name, given_name")
                    .query(PersonView.class).list();
        }
        Set<UUID> centres = access.centresWhere(actor, Permission.WORKFORCE_READ);
        if (centres.isEmpty()) {
            access.requireAnywhere(actor, Permission.WORKFORCE_READ, "workforce.person.list", "person");
        }
        return jdbc.sql("""
                select pe.id, pe.employee_no, pe.given_name, pe.family_name, pe.email, pe.is_demo as demo, pe.status, pe.version
                from workforce.person pe
                where exists (select 1 from workforce.posting p join workforce.establishment e on e.id = p.establishment_id
                              where p.person_id = pe.id and e.centre_id in (:centres) and (p.valid_to is null or p.valid_to >= current_date))
                   or (pe.created_by = :me and not exists (select 1 from workforce.posting p where p.person_id = pe.id))
                order by pe.family_name, pe.given_name
                """).param("centres", new ArrayList<>(centres)).param("me", actor.userId()).query(PersonView.class).list();
    }

    @Transactional(readOnly = true)
    public PersonDetail personDetail(Actor actor, UUID personId) {
        PersonView person = personRow(personId);
        List<PostingView> postings = postingRows(personId);
        boolean allowed = access.holds(actor, Permission.WORKFORCE_READ, Scope.tenant(actor.tenantId()))
                || postings.stream().anyMatch(p -> access.holds(actor, Permission.WORKFORCE_READ, Scope.centre(p.centreId())))
                || addedByActorAndNotPosted(actor, personId);
        if (!allowed) {
            access.require(actor, Permission.WORKFORCE_READ, Scope.tenant(actor.tenantId()), "workforce.person.read",
                    "person", personId.toString());
        }
        audit.recordIndependently(AuditEntry.success(actor, "workforce.person.read", "person", personId, null, Map.of()));
        return new PersonDetail(person, postings);
    }

    /** An administrator of some centres may finish a record they just added, before it has a centre. */
    private boolean addedByActorAndNotPosted(Actor actor, UUID personId) {
        return jdbc.sql("""
                select exists(select 1 from workforce.person pe where pe.id = :p and pe.created_by = :me
                              and not exists (select 1 from workforce.posting po where po.person_id = pe.id))""")
                .param("p", personId).param("me", actor.userId()).query(Boolean.class).single();
    }

    private boolean mayManage(Actor actor, UUID personId) {
        return access.holds(actor, Permission.WORKFORCE_PERSON_MANAGE, Scope.tenant(actor.tenantId()))
                || activePostings(personId).stream().anyMatch(p -> access.holds(actor, Permission.WORKFORCE_PERSON_MANAGE, Scope.centre(p.centreId())))
                || (addedByActorAndNotPosted(actor, personId) && !access.centresWhere(actor, Permission.WORKFORCE_PERSON_MANAGE).isEmpty());
    }

    @Transactional(readOnly = true)
    public PersonProfile profile(Actor actor, UUID personId) {
        personDetail(actor, personId); // the access check and the audit entry for opening the record
        boolean manage = mayManage(actor, personId);
        return profileRow(personId, manage || personId.equals(actor.personId()), manage);
    }

    @Transactional(readOnly = true)
    public PersonProfile myProfile(Actor actor) {
        return profileRow(ownPerson(actor), true, mayManage(actor, actor.personId()));
    }

    @Transactional
    public PersonProfile updateProfile(Actor actor, UUID personId, WorkforceModels.UpdatePerson cmd) {
        PersonView before = personRow(personId);
        if (!mayManage(actor, personId)) {
            access.require(actor, Permission.WORKFORCE_PERSON_MANAGE, Scope.tenant(actor.tenantId()), "workforce.person.update",
                    "person", personId.toString());
        }
        int updated;
        try {
            updated = jdbc.sql("""
                    update workforce.person set title = :title, given_name = :given, family_name = :family, email = :email, mobile = :mobile,
                           qualification = :qualification, specialisation = :specialisation, registration_no = :regNo,
                           registration_council = :regCouncil, registration_valid_to = :regTo, joined_on = :joined,
                           alternate_phone = :alternate, address = :address, emergency_contact_name = :ecName,
                           emergency_contact_phone = :ecPhone, version = version + 1
                    where id = :id and version = :v
                    """).param("title", clean(cmd.title())).param("given", cmd.givenName().trim()).param("family", cmd.familyName().trim())
                    .param("email", cmd.email().trim()).param("mobile", clean(cmd.mobile()))
                    .param("qualification", clean(cmd.qualification())).param("specialisation", clean(cmd.specialisation()))
                    .param("regNo", clean(cmd.registrationNo())).param("regCouncil", clean(cmd.registrationCouncil()))
                    .param("regTo", cmd.registrationValidTo()).param("joined", cmd.joinedOn())
                    .param("alternate", clean(cmd.alternatePhone())).param("address", clean(cmd.address()))
                    .param("ecName", clean(cmd.emergencyContactName())).param("ecPhone", clean(cmd.emergencyContactPhone()))
                    .param("id", personId).param("v", cmd.expectedVersion()).update();
        } catch (DuplicateKeyException e) {
            throw new ConflictException("duplicate", "A person with this email already exists");
        }
        requireUpdated(updated);
        // Values of private fields are not copied into the audit trail, only who changed the record and the identity fields.
        audit.record(AuditEntry.success(actor, "workforce.person.update", "person", personId, null,
                Map.of("nameBefore", before.givenName() + " " + before.familyName(), "nameAfter", cmd.givenName().trim() + " " + cmd.familyName().trim(),
                        "emailChanged", !before.email().equals(cmd.email().trim()))));
        if (!before.givenName().equals(cmd.givenName().trim()) || !before.familyName().equals(cmd.familyName().trim())
                || !before.email().equals(cmd.email().trim())) {
            logins.forEach(l -> l.detailsChanged(personId, cmd.email().trim(), cmd.givenName().trim(), cmd.familyName().trim()));
        }
        return profileRow(personId, true, true);
    }

    @Transactional
    public PersonProfile updateMyProfile(Actor actor, WorkforceModels.UpdateMyProfile cmd) {
        UUID personId = ownPerson(actor);
        requireUpdated(jdbc.sql("""
                update workforce.person set mobile = :mobile, alternate_phone = :alternate, address = :address,
                       emergency_contact_name = :ecName, emergency_contact_phone = :ecPhone, version = version + 1
                where id = :id and version = :v
                """).param("mobile", clean(cmd.mobile())).param("alternate", clean(cmd.alternatePhone())).param("address", clean(cmd.address()))
                .param("ecName", clean(cmd.emergencyContactName())).param("ecPhone", clean(cmd.emergencyContactPhone()))
                .param("id", personId).param("v", cmd.expectedVersion()).update());
        audit.record(AuditEntry.success(actor, "workforce.person.update-own", "person", personId, null, Map.of()));
        return myProfile(actor);
    }

    // ---------------------------------------------------------------- used by the access module, which checks who may do this

    /** Test staff do not fill the places of real staff (ADR-0023). Posting p, person :p. */
    private static final String SAME_KIND = "(select x.is_demo from workforce.person x where x.id = p.person_id)"
            + " = (select y.is_demo from workforce.person y where y.id = :p)";

    /** A new staff record with the details known on the first day. */
    public UUID addStaffRecord(Actor actor, WorkforceModels.CreatePerson cmd, String title, String mobile, String registrationNo, boolean demo) {
        UUID id = insertPerson(actor.tenantId(), cmd, demo, actor).id();
        jdbc.sql("update workforce.person set title = :t, mobile = :m, registration_no = :r, joined_on = current_date where id = :id")
                .param("t", clean(title)).param("m", clean(mobile)).param("r", clean(registrationNo)).param("id", id).update();
        return id;
    }

    /** Posts the person in the position at the centre, or changes the last day of the current posting. */
    public UUID postForRole(Actor actor, UUID personId, UUID centreId, String positionCode, LocalDate validTo) {
        UUID establishment = jdbc.sql("""
                select e.id from workforce.establishment e join workforce.position_definition pd on pd.id = e.position_id
                left join org.centre_department cd on cd.id = e.centre_department_id
                where e.centre_id = :c and pd.code = :p and (e.valid_to is null or e.valid_to >= current_date)
                  and (cd.id is null or cd.valid_to is null or cd.valid_to > current_date)
                order by e.valid_from limit 1 for update of e""").param("c", centreId).param("p", positionCode).query(UUID.class).optional()
                .orElseThrow(() -> new RuleViolationException("workforce.position-not-at-centre",
                        "This branch does not have this position. Enable the department and establish the position there first"));
        UUID current = jdbc.sql("""
                update workforce.posting set valid_to = cast(:to as date), version = version + 1
                where id = (select id from workforce.posting where person_id = :p and establishment_id = :e
                            and (valid_to is null or valid_to >= current_date) order by valid_from limit 1) returning id""")
                .param("to", validTo).param("p", personId).param("e", establishment).query(UUID.class).optional().orElse(null);
        if (current != null) {
            return current;
        }
        // Switching a branch on is the decision to staff it: the approved number follows if it is already reached.
        jdbc.sql("""
                update workforce.establishment e set approved_headcount = approved_headcount + 1, version = version + 1
                where e.id = :e and approved_headcount <= (select count(*) from workforce.posting p where p.establishment_id = e.id
                                                           and (p.valid_to is null or p.valid_to >= current_date) and %s)""".formatted(SAME_KIND))
                .param("e", establishment).param("p", personId).update();
        UUID id = jdbc.sql("""
                insert into workforce.posting (tenant_id, person_id, establishment_id, fte, valid_from, valid_to)
                values (:t, :p, :e, 1.00, current_date, :to) returning id""").param("t", actor.tenantId()).param("p", personId)
                .param("e", establishment).param("to", validTo).query(UUID.class).single();
        audit.record(AuditEntry.success(actor, "workforce.posting.add", "posting", id, Scope.centre(centreId),
                Map.of("personId", personId.toString(), "establishmentId", establishment.toString(), "via", "branch switch")));
        return id;
    }

    public void endPostForRole(Actor actor, UUID personId, UUID centreId, String positionCode) {
        List<UUID> ended = jdbc.sql("""
                update workforce.posting set valid_to = greatest(valid_from, current_date), version = version + 1
                where person_id = :p and (valid_to is null or valid_to > current_date) and establishment_id in (
                    select e.id from workforce.establishment e join workforce.position_definition pd on pd.id = e.position_id
                    where e.centre_id = :c and pd.code = :code) returning id""")
                .param("p", personId).param("c", centreId).param("code", positionCode).query(UUID.class).list();
        ended.forEach(id -> audit.record(AuditEntry.success(actor, "workforce.posting.end", "posting", id, Scope.centre(centreId),
                Map.of("personId", personId.toString(), "via", "branch switch"))));
    }

    private static UUID ownPerson(Actor actor) {
        if (actor.personId() == null) {
            throw new NotFoundException("This login has no staff record");
        }
        return actor.personId();
    }

    private static void requireUpdated(int rows) {
        if (rows == 0) {
            throw new ConflictException("workforce.person.stale", "The record was changed by someone else; open it again");
        }
    }

    private static String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private PersonProfile profileRow(UUID personId, boolean showPrivate, boolean editable) {
        return jdbc.sql("""
                select id as person_id, employee_no, title, given_name, family_name, email, mobile, qualification, specialisation,
                       registration_no, registration_council, registration_valid_to, joined_on,
                       case when :p then alternate_phone end as alternate_phone, case when :p then address end as address,
                       case when :p then emergency_contact_name end as emergency_contact_name,
                       case when :p then emergency_contact_phone end as emergency_contact_phone,
                       cast(:p as boolean) as private_visible, cast(:e as boolean) as editable, version
                from workforce.person where id = :id
                """).param("p", showPrivate).param("e", editable).param("id", personId).query(PersonProfile.class).optional()
                .orElseThrow(() -> new NotFoundException("Person not found"));
    }

    @Transactional
    public PostingView addPosting(Actor actor, UUID personId, WorkforceModels.AddPosting cmd) {
        var est = jdbc.sql("""
                select id, centre_id, approved_headcount, valid_to from workforce.establishment where id = :id for update
                """).param("id", cmd.establishmentId())
                .query((rs, i) -> new Object[] {rs.getObject("centre_id", UUID.class), rs.getInt("approved_headcount"),
                        rs.getObject("valid_to", LocalDate.class)})
                .optional().orElseThrow(() -> new NotFoundException("Establishment not found"));
        UUID centreId = (UUID) est[0];
        Scope scope = Scope.centre(centreId);
        access.require(actor, Permission.WORKFORCE_PERSON_MANAGE, scope, "workforce.posting.add", "person", personId.toString());
        personRow(personId);
        if (est[2] != null && ((LocalDate) est[2]).isBefore(LocalDate.now())) {
            throw new RuleViolationException("workforce.establishment-closed", "The establishment is closed");
        }
        int filled = jdbc.sql("""
                select count(*) from workforce.posting p where p.establishment_id = :e and (p.valid_to is null or p.valid_to >= current_date)
                  and %s""".formatted(SAME_KIND)).param("p", personId).param("e", cmd.establishmentId()).query(Integer.class).single();
        if (filled >= (int) est[1]) {
            throw new RuleViolationException("workforce.headcount-full", "The approved headcount for this establishment is filled");
        }
        LocalDate from = cmd.validFrom() == null ? LocalDate.now() : cmd.validFrom();
        if (cmd.validTo() != null && cmd.validTo().isBefore(from)) {
            throw new RuleViolationException("workforce.dates", "The posting ends before it starts");
        }
        BigDecimal fte = cmd.fte() == null ? BigDecimal.ONE : cmd.fte();
        UUID id = jdbc.sql("""
                insert into workforce.posting (tenant_id, person_id, establishment_id, fte, valid_from, valid_to)
                values (:t, :p, :e, :fte, :from, :to) returning id
                """).param("t", actor.tenantId()).param("p", personId).param("e", cmd.establishmentId())
                .param("fte", fte).param("from", from).param("to", cmd.validTo()).query(UUID.class).single();
        Map<String, Object> details = new HashMap<>();
        details.put("personId", personId.toString());
        details.put("establishmentId", cmd.establishmentId().toString());
        details.put("validFrom", from.toString());
        details.put("validTo", String.valueOf(cmd.validTo()));
        audit.record(AuditEntry.success(actor, "workforce.posting.add", "posting", id, scope, details));
        return postingRows(personId).stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public PostingView endPosting(Actor actor, UUID postingId, WorkforceModels.EndPosting cmd) {
        PostingRef ref = posting(postingId).orElseThrow(() -> new NotFoundException("Posting not found"));
        Scope scope = Scope.centre(ref.centreId());
        access.require(actor, Permission.WORKFORCE_PERSON_MANAGE, scope, "workforce.posting.end", "posting", postingId.toString());
        int updated = jdbc.sql("""
                update workforce.posting set valid_to = :to, version = version + 1
                where id = :id and version = :v and valid_from <= :to
                """).param("to", cmd.validTo()).param("id", postingId).param("v", cmd.expectedVersion()).update();
        if (updated == 0) {
            throw new ConflictException("workforce.posting.stale", "The posting was changed by someone else, or the end date is before its start");
        }
        audit.record(AuditEntry.success(actor, "workforce.posting.end", "posting", postingId, scope,
                Map.of("validTo", cmd.validTo().toString())));
        return postingRows(ref.personId()).stream().filter(p -> p.id().equals(postingId)).findFirst().orElseThrow();
    }

    private PersonView personRow(UUID id) {
        return jdbc.sql("select id, employee_no, given_name, family_name, email, is_demo as demo, status, version from workforce.person where id = :id")
                .param("id", id).query(PersonView.class).optional()
                .orElseThrow(() -> new NotFoundException("Person not found"));
    }

    private List<PostingView> postingRows(UUID personId) {
        return jdbc.sql(POSTING_SELECT + " where p.person_id = :id order by p.valid_from desc")
                .param("id", personId).query(PostingView.class).list();
    }
}
