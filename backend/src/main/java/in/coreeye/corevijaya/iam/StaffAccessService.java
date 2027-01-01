package in.coreeye.corevijaya.iam;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.iam.StaffAccessModels.AccessChange;
import in.coreeye.corevijaya.iam.StaffAccessModels.Branch;
import in.coreeye.corevijaya.iam.StaffAccessModels.GivableRole;
import in.coreeye.corevijaya.iam.StaffAccessModels.StaffAccess;
import in.coreeye.corevijaya.iam.StaffAccessModels.StaffGrant;
import in.coreeye.corevijaya.iam.StaffAccessModels.StaffMember;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.kernel.ScopeType;
import in.coreeye.corevijaya.org.OrgDirectory;
import in.coreeye.corevijaya.workforce.WorkforceModels;
import in.coreeye.corevijaya.workforce.WorkforceService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Access levels and the branch switch (ADR-0019). A role may give other roles (iam.role_may_give)
 * at the branches where its holder works, in one step and with immediate effect. The limits:
 * nobody changes their own access; nobody changes a person whose role they could not give
 * (a manager cannot touch an administrator); every change is audited and listed on the screen.
 * Roles that nobody may give this way, such as the developer's, keep the two-person rule.
 */
@Service
public class StaffAccessService {

    private record Giving(UUID givesRoleId, Scope scope) {
    }

    private record Held(UUID assignmentId, UUID userId, UUID roleId, String roleName, Scope scope, LocalDate validFrom, LocalDate validTo,
                        boolean senior) {
    }

    record Account(UUID userId, UUID personId, String name, String username, String status) {
    }

    /** Access that counts now or is already arranged for a later day. */
    private static final String HELD_SQL = """
            select ra.id, ra.user_id, ra.role_id, r.name as role_name, ra.scope_type, ra.scope_id, ra.valid_from, ra.valid_to,
                   (r.is_system or exists(select 1 from iam.role_may_give g where g.role_id = r.id)) as senior
            from iam.role_assignment ra join iam.role r on r.id = ra.role_id
            where ra.kind = 'ACCESS' and ra.status = 'ACTIVE' and (ra.valid_to is null or ra.valid_to >= current_date)
            """;

    private final JdbcClient jdbc;
    private final AccessControl access;
    private final AccessEvaluator evaluator;
    private final AuditLog audit;
    private final IamSupport support;
    private final OrgDirectory org;
    private final WorkforceService workforce;
    private final UserService users;

    StaffAccessService(JdbcClient jdbc, AccessControl access, AccessEvaluator evaluator, AuditLog audit, IamSupport support, OrgDirectory org,
                       WorkforceService workforce, UserService users) {
        this.jdbc = jdbc;
        this.access = access;
        this.evaluator = evaluator;
        this.audit = audit;
        this.support = support;
        this.org = org;
        this.workforce = workforce;
        this.users = users;
    }

    // ---------------------------------------------------------------- the screen

    @Transactional(readOnly = true)
    public StaffAccess overview(Actor actor) {
        Set<UUID> visible = access.centresWhere(actor, Permission.IAM_ASSIGNMENT_READ);
        if (visible.isEmpty()) {
            access.requireAnywhere(actor, Permission.IAM_ASSIGNMENT_READ, "iam.staff-access.view", "user_account");
        }
        boolean everybody = access.holds(actor, Permission.IAM_ASSIGNMENT_READ, Scope.tenant(actor.tenantId()));
        Map<UUID, Branch> branches = new LinkedHashMap<>();
        org.allCentres().stream().filter(c -> visible.contains(c.id()) && "ACTIVE".equals(c.status()))
                .forEach(c -> branches.put(c.id(), new Branch(c.id(), c.code(), c.name())));

        List<Giving> giving = giving(actor);
        List<GivableRole> roles = new ArrayList<>();
        jdbc.sql("""
                select r.id, r.code, r.name from iam.role r where r.status = 'ACTIVE'
                  and exists (select 1 from iam.role_version v where v.role_id = r.id and v.status = 'PUBLISHED') order by r.name""")
                .query((rs, i) -> new GivableRole(rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("name"), List.of())).list()
                .forEach(r -> {
                    List<UUID> at = branches.keySet().stream().filter(c -> mayGive(actor, giving, r.roleId(), c)).toList();
                    if (!at.isEmpty()) {
                        roles.add(new GivableRole(r.roleId(), r.code(), r.name(), at));
                    }
                });

        Map<UUID, List<Held>> held = new LinkedHashMap<>();
        jdbc.sql(HELD_SQL + " order by r.name").query((rs, i) -> held(rs)).list()
                .forEach(h -> held.computeIfAbsent(h.userId(), k -> new ArrayList<>()).add(h));
        // Everybody who works or has worked at a branch this person looks after.
        Set<UUID> related = new HashSet<>();
        if (!everybody) {
            related.addAll(jdbc.sql("""
                    select ra.user_id from iam.role_assignment ra where ra.kind = 'ACCESS' and ra.scope_type = 'CENTRE' and ra.scope_id in (:c)
                      and ra.status in ('ACTIVE', 'REVOKED')
                    union select u.id from iam.user_account u join workforce.posting p on p.person_id = u.person_id
                      join workforce.establishment e on e.id = p.establishment_id where e.centre_id in (:c)
                    """).param("c", new ArrayList<>(visible)).query(UUID.class).list());
        }
        List<StaffMember> staff = accounts(null).stream().filter(a -> everybody || related.contains(a.userId())).map(a -> {
            List<Held> theirs = held.getOrDefault(a.userId(), List.of());
            String locked = lockedReason(actor, giving, a.userId(), theirs);
            List<StaffGrant> grants = theirs.stream()
                    .filter(h -> h.scope().type() != ScopeType.CENTRE || branches.containsKey(h.scope().id()))
                    .map(h -> {
                        boolean centre = h.scope().type() == ScopeType.CENTRE;
                        return new StaffGrant(h.roleId(), h.roleName(), centre ? h.scope().id() : null,
                                centre ? branches.get(h.scope().id()).name() : support.scopeName(h.scope().type().name(), h.scope().id()),
                                h.validFrom(), h.validTo(), locked == null && centre && mayGive(actor, giving, h.roleId(), h.scope().id()));
                    }).toList();
            return new StaffMember(a.userId(), a.personId(), a.name(), a.username(), "ACTIVE".equals(a.status()),
                    locked == null && !roles.isEmpty(), locked, grants);
        }).toList();
        return new StaffAccess(List.copyOf(branches.values()), roles, staff, recent(actor, everybody, visible));
    }

    private List<AccessChange> recent(Actor actor, boolean everybody, Set<UUID> visible) {
        return jdbc.sql("""
                select * from (
                    select coalesce(ra.decided_at, ra.requested_at) as at, coalesce(ra.decided_by, ra.requested_by) as by_user, ra.user_id,
                           ra.role_id, ra.scope_type, ra.scope_id, true as turned_on
                    from iam.role_assignment ra where ra.kind = 'ACCESS' and ra.status in ('ACTIVE', 'REVOKED')
                    union all
                    select ra.revoked_at, ra.revoked_by, ra.user_id, ra.role_id, ra.scope_type, ra.scope_id, false
                    from iam.role_assignment ra where ra.kind = 'ACCESS' and ra.status = 'REVOKED' and ra.revoked_at is not null
                ) x where x.at > now() - interval '30 days' and (:all or (x.scope_type = 'CENTRE' and x.scope_id in (:c)))
                order by x.at desc limit 50
                """).param("all", everybody).param("c", visible.isEmpty() ? List.of(actor.tenantId()) : new ArrayList<>(visible))
                .query((rs, i) -> new Object[] {rs.getObject("at", java.time.OffsetDateTime.class), rs.getObject("by_user", UUID.class),
                        rs.getObject("user_id", UUID.class), rs.getObject("role_id", UUID.class), rs.getString("scope_type"),
                        rs.getObject("scope_id", UUID.class), rs.getBoolean("turned_on")}).list().stream()
                .map(r -> {
                    var role = jdbc.sql("""
                            select r.name, (r.is_system or exists(select 1 from iam.role_may_give g where g.role_id = r.id)) as senior
                            from iam.role r where r.id = :r""").param("r", r[3])
                            .query((rs, i) -> new Object[] {rs.getString("name"), rs.getBoolean("senior")}).single();
                    return new AccessChange((java.time.OffsetDateTime) r[0], nameOf((UUID) r[1]), nameOf((UUID) r[2]), (String) role[0],
                            support.scopeName((String) r[4], (UUID) r[5]), (boolean) r[6], (boolean) role[1]);
                }).toList();
    }

    // ---------------------------------------------------------------- changes

    @Transactional
    public StaffMember switchAccess(Actor actor, UUID userId, StaffAccessModels.SwitchAccess cmd) {
        String action = cmd.on() ? "iam.staff-access.on" : "iam.staff-access.off";
        Account target = lockedAccount(userId);
        requireMayChange(actor, action, target);
        requireMayGive(actor, action, userId, cmd.roleId(), cmd.centreId());
        if (cmd.on()) {
            if (!"ACTIVE".equals(target.status())) {
                throw new RuleViolationException("iam.user.disabled", "The login is closed; open it again first");
            }
            on(actor, target, cmd.roleId(), cmd.centreId(), cmd.validTo(), cmd.reason());
        } else {
            off(actor, target, cmd.roleId(), cmd.centreId(), cmd.reason());
        }
        return member(actor, userId);
    }

    /** One step for a new employee: the staff record, the login and the branches. Nothing is created if any part is refused. */
    @Transactional
    public IamModels.UserCreated addStaff(Actor actor, StaffAccessModels.AddStaff cmd) {
        String action = "iam.staff.add";
        Set<String> seen = new HashSet<>();
        for (StaffAccessModels.StaffGrantRequest g : cmd.access()) {
            requireMayGive(actor, action, null, g.roleId(), g.centreId());
            if (!seen.add(g.roleId() + "/" + g.centreId())) {
                throw new RuleViolationException("iam.staff-access.twice", "The same role is listed twice for one branch");
            }
        }
        boolean demo = Boolean.TRUE.equals(cmd.testLogin()) || jdbc.sql("select is_demo from org.tenant where id = :t").param("t", actor.tenantId()).query(Boolean.class).single();
        UUID person = workforce.addStaffRecord(actor, new WorkforceModels.CreatePerson(cmd.givenName(), cmd.familyName(), cmd.email()),
                cmd.title(), cmd.mobile(), cmd.registrationNo(), demo);
        IamModels.UserCreated created = users.createAccount(actor, person, null);
        Account target = lockedAccount(created.user().id());
        for (StaffAccessModels.StaffGrantRequest g : cmd.access()) {
            on(actor, target, g.roleId(), g.centreId(), g.validTo(), "New staff member");
        }
        return created;
    }

    /**
     * New one-time password and/or new authenticator. Whoever resets a login could use it, so this needs the same level as
     * giving all of that person's access. For the developer and owner it is done on the server (core-vijaya reset-login).
     */
    @Transactional
    public StaffAccessModels.LoginReset resetLogin(Actor actor, UUID userId, StaffAccessModels.ResetLogin cmd) {
        String action = "iam.staff-login.reset";
        Account target = lockedAccount(userId);
        requireMayChange(actor, action, target);
        List<Giving> giving = giving(actor);
        List<Held> theirs = heldBy(userId);
        if (theirs.isEmpty()) {
            refuse(actor, action, userId, "This person has no access now; switch a branch on first");
        }
        for (Held h : theirs) {
            if (h.scope().type() != ScopeType.CENTRE || !mayGive(actor, giving, h.roleId(), h.scope().id())) {
                refuse(actor, action, userId, "This person also works as " + h.roleName() + " at " + support.scopeName(h.scope().type().name(), h.scope().id())
                        + ". Somebody who gives that access must reset the login");
            }
        }
        String password = users.resetLogin(userId, cmd.password(), cmd.phone(), sessions -> audit.record(AuditEntry.success(actor, action,
                "user_account", userId, null, IamSupport.details("username", target.username(), "reason", cmd.reason(),
                        "password", cmd.password(), "phone", cmd.phone(), "sessionsEnded", sessions))));
        return new StaffAccessModels.LoginReset(target.name(), target.username(), password, UserService.resetInstructions(cmd.password(), cmd.phone()));
    }

    @Transactional
    public StaffMember setLogin(Actor actor, UUID userId, StaffAccessModels.SetStaffLogin cmd) {
        String action = cmd.active() ? "iam.staff-login.open" : "iam.staff-login.close";
        Account target = lockedAccount(userId);
        requireMayChange(actor, action, target);
        List<Giving> giving = giving(actor);
        if (cmd.active()) {
            // The person must belong to a branch this person gives access at.
            boolean known = jdbc.sql("select role_id, scope_id from iam.role_assignment where user_id = :u and kind = 'ACCESS' and scope_type = 'CENTRE'")
                    .param("u", userId).query((rs, i) -> new UUID[] {rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)}).list().stream()
                    .anyMatch(r -> mayGive(actor, giving, r[0], r[1]));
            if (!known) {
                refuse(actor, action, userId, "This person never worked at a branch where you give access");
            }
        } else {
            List<Held> theirs = heldBy(userId);
            for (Held h : theirs) {
                if (h.scope().type() != ScopeType.CENTRE || !mayGive(actor, giving, h.roleId(), h.scope().id())) {
                    refuse(actor, action, userId, "This person also works as " + h.roleName() + " at " + support.scopeName(h.scope().type().name(), h.scope().id())
                            + ". Somebody who gives that access must close the login; you can switch off your own branch");
                }
            }
            theirs.forEach(h -> off(actor, target, h.roleId(), h.scope().id(), cmd.reason()));
        }
        users.setLoginActive(actor, userId, cmd.active(), cmd.reason());
        return member(actor, userId);
    }

    /** Set up by the operator's organisation setup: who may give what, and the position behind a role. Adds only. */
    @Transactional
    public void defineLevel(Actor actor, UUID roleId, String positionCode, Set<UUID> gives) {
        access.require(actor, Permission.IAM_ROLE_APPROVE, Scope.tenant(actor.tenantId()), "iam.role.level", "role", roleId.toString());
        int changed = jdbc.sql("update iam.role set position_code = :p where id = :r and position_code is distinct from :p")
                .param("p", positionCode).param("r", roleId).update();
        for (UUID g : gives) {
            changed += jdbc.sql("insert into iam.role_may_give (role_id, gives_role_id, tenant_id) values (:r, :g, :t) on conflict do nothing")
                    .param("r", roleId).param("g", g).param("t", actor.tenantId()).update();
        }
        if (changed > 0) {
            audit.record(AuditEntry.success(actor, "iam.role.level", "role", roleId, Scope.tenant(actor.tenantId()),
                    IamSupport.details("position", String.valueOf(positionCode), "gives", gives.toString())));
        }
    }

    private void on(Actor actor, Account target, UUID roleId, UUID centreId, LocalDate validTo, String reason) {
        if (validTo != null && validTo.isBefore(LocalDate.now())) {
            throw new RuleViolationException("iam.assignment.dates", "The last day is in the past");
        }
        support.validScope(actor.tenantId(), "CENTRE", centreId);
        String position = jdbc.sql("""
                select coalesce(r.position_code, '') from iam.role r join iam.role_version v on v.role_id = r.id and v.status = 'PUBLISHED'
                where r.id = :r and r.status = 'ACTIVE'""").param("r", roleId).query(String.class).optional()
                .orElseThrow(() -> new RuleViolationException("iam.role.not-published", "The role has no published version"));
        List<Held> same = heldBy(target.userId()).stream().filter(h -> h.roleId().equals(roleId) && h.scope().equals(Scope.centre(centreId))).toList();
        if (same.size() == 1 && java.util.Objects.equals(same.getFirst().validTo(), validTo) && !same.getFirst().validFrom().isAfter(LocalDate.now())) {
            return;
        }
        same.forEach(h -> markRevoked(actor, h.assignmentId(), "Replaced: new last day"));
        UUID posting = position.isEmpty() ? null : workforce.postForRole(actor, target.personId(), centreId, position, validTo);
        String why = reason == null || reason.isBlank() ? "Switched on" : reason.trim();
        UUID id = jdbc.sql("""
                insert into iam.role_assignment (tenant_id, kind, user_id, role_id, scope_type, scope_id, posting_id, valid_from, valid_to,
                    status, reason, requested_by, decided_at, direct)
                values (:t, 'ACCESS', :u, :r, 'CENTRE', :c, :p, current_date, :to, 'ACTIVE', :why, :by, now(), true) returning id
                """).param("t", actor.tenantId()).param("u", target.userId()).param("r", roleId).param("c", centreId).param("p", posting)
                .param("to", validTo).param("why", why).param("by", actor.userId()).query(UUID.class).single();
        changed(target.userId());
        audit.record(AuditEntry.success(actor, "iam.staff-access.on", "role_assignment", id, Scope.centre(centreId),
                IamSupport.details("userId", target.userId().toString(), "roleId", roleId.toString(), "validTo", String.valueOf(validTo), "reason", why)));
    }

    private void off(Actor actor, Account target, UUID roleId, UUID centreId, String reason) {
        String why = reason == null || reason.isBlank() ? "Switched off" : reason.trim();
        for (Held h : heldBy(target.userId())) {
            if (h.roleId().equals(roleId) && h.scope().equals(Scope.centre(centreId))) {
                markRevoked(actor, h.assignmentId(), why);
                audit.record(AuditEntry.success(actor, "iam.staff-access.off", "role_assignment", h.assignmentId(), h.scope(),
                        IamSupport.details("userId", target.userId().toString(), "roleId", roleId.toString(), "reason", why)));
            }
        }
        jdbc.sql("select position_code from iam.role where id = :r and position_code is not null").param("r", roleId).query(String.class).optional()
                .ifPresent(p -> workforce.endPostForRole(actor, target.personId(), centreId, p));
        changed(target.userId());
    }

    private void markRevoked(Actor actor, UUID assignmentId, String why) {
        jdbc.sql("""
                update iam.role_assignment set status = 'REVOKED', decision_note = :why, revoked_by = :by, revoked_at = now(),
                       valid_to = greatest(valid_from, least(coalesce(valid_to, current_date), current_date)), version = version + 1
                where id = :id and status = 'ACTIVE'""").param("why", why).param("by", actor.userId()).param("id", assignmentId).update();
    }

    /** Takes effect on the person's next click: access is read again for every request. */
    private void changed(UUID userId) {
        jdbc.sql("update iam.user_account set access_version = access_version + 1 where id = :u").param("u", userId).update();
        AccessEvaluator.forgetRequestCache();
    }

    // ---------------------------------------------------------------- rules

    private List<Giving> giving(Actor actor) {
        return jdbc.sql("""
                select g.gives_role_id, ra.scope_type, ra.scope_id from iam.role_assignment ra join iam.role_may_give g on g.role_id = ra.role_id
                join iam.role r on r.id = ra.role_id and r.status = 'ACTIVE'
                where ra.user_id = :u and ra.kind = 'ACCESS' and ra.status = 'ACTIVE'
                  and ra.valid_from <= current_date and (ra.valid_to is null or ra.valid_to >= current_date)""").param("u", actor.userId())
                .query((rs, i) -> new Giving(rs.getObject("gives_role_id", UUID.class),
                        new Scope(ScopeType.valueOf(rs.getString("scope_type")), rs.getObject("scope_id", UUID.class)))).list();
    }

    private boolean covers(Actor actor, List<Giving> giving, UUID roleId, Scope scope) {
        return giving.stream().anyMatch(g -> g.givesRoleId().equals(roleId) && evaluator.covers(g.scope(), scope, actor.tenantId()));
    }

    private boolean mayGive(Actor actor, List<Giving> giving, UUID roleId, UUID centreId) {
        return covers(actor, giving, roleId, Scope.centre(centreId)) && access.holds(actor, Permission.IAM_ASSIGNMENT_REQUEST, Scope.centre(centreId));
    }

    /** For the two-person flow: a role that gives another role is also the authority to request it. */
    boolean mayRequest(Actor actor, UUID roleId, Scope scope) {
        return roleId != null && covers(actor, giving(actor), roleId, scope);
    }

    private String lockedReason(Actor actor, List<Giving> giving, UUID userId, List<Held> theirs) {
        if (userId.equals(actor.userId())) {
            return "You cannot change your own access";
        }
        return theirs.stream().filter(h -> h.senior() && !covers(actor, giving, h.roleId(), h.scope())).findFirst()
                .map(h -> "Only a higher level can change a person who is " + h.roleName()).orElse(null);
    }

    private void requireMayChange(Actor actor, String action, Account target) {
        String locked = lockedReason(actor, giving(actor), target.userId(), heldBy(target.userId()));
        if (locked != null) {
            refuse(actor, action, target.userId(), locked);
        }
    }

    private void requireMayGive(Actor actor, String action, UUID userId, UUID roleId, UUID centreId) {
        if (!mayGive(actor, giving(actor), roleId, centreId)) {
            refuse(actor, action, userId, "Your access level does not include giving this role at this branch");
        }
    }

    private void refuse(Actor actor, String action, UUID userId, String message) {
        audit.recordIndependently(AuditEntry.denied(actor, action, "user_account", userId == null ? null : userId.toString(), null, message));
        throw new RuleViolationException("iam.staff-access.refused", message);
    }

    // ---------------------------------------------------------------- rows

    private StaffMember member(Actor actor, UUID userId) {
        return overview(actor).staff().stream().filter(s -> s.userId().equals(userId)).findFirst()
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    private List<Held> heldBy(UUID userId) {
        return jdbc.sql(HELD_SQL + " and ra.user_id = :u").param("u", userId).query((rs, i) -> held(rs)).list();
    }

    private static Held held(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Held(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class), rs.getObject("role_id", UUID.class),
                rs.getString("role_name"), new Scope(ScopeType.valueOf(rs.getString("scope_type")), rs.getObject("scope_id", UUID.class)),
                rs.getObject("valid_from", LocalDate.class), rs.getObject("valid_to", LocalDate.class), rs.getBoolean("senior"));
    }

    private static final String ACCOUNT_SQL = """
            select u.id as user_id, u.person_id, concat_ws(' ', p.title, p.given_name, p.family_name) as name, u.username, u.status
            from iam.user_account u join workforce.person p on p.id = u.person_id
            """;

    private List<Account> accounts(UUID userId) {
        return userId == null ? jdbc.sql(ACCOUNT_SQL + " order by p.given_name, p.family_name").query(Account.class).list()
                : jdbc.sql(ACCOUNT_SQL + " where u.id = :u").param("u", userId).query(Account.class).list();
    }

    /** Locks the account so that two people changing the same person wait for each other. */
    private Account lockedAccount(UUID userId) {
        jdbc.sql("select id from iam.user_account where id = :u for update").param("u", userId).query(UUID.class).optional()
                .orElseThrow(() -> new NotFoundException("User not found"));
        return accounts(userId).getFirst();
    }

    private String nameOf(UUID userId) {
        return userId == null ? "" : accounts(userId).stream().map(Account::name).findFirst().orElse("");
    }
}
