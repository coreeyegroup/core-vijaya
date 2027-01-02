package in.coreeye.corevijaya.setup;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.setup.ChecklistModels.CheckMark;
import in.coreeye.corevijaya.setup.ChecklistModels.Checklist;
import in.coreeye.corevijaya.setup.ChecklistModels.Training;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Training, opening and daily lists: the text comes from setup/checklists.json, the ticks from the database. */
@Service
public class ChecklistService {

    /** In a training list: somebody who runs the branch confirms that the person can work alone. */
    static final String TRAINED = "TRAINED";

    private static final String NAME_OF_USER = "(select trim(p.given_name || ' ' || p.family_name) from iam.user_account u "
            + "join workforce.person p on p.id = u.person_id where u.id = m.marked_by)";

    private final List<Checklist> lists;
    private final JdbcClient jdbc;
    private final AccessControl access;
    private final AuditLog audit;

    ChecklistService(JdbcClient jdbc, AccessControl access, AuditLog audit, JsonMapper json) throws IOException {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        try (InputStream in = ChecklistService.class.getResourceAsStream("/setup/checklists.json")) {
            this.lists = List.of(json.readValue(in, Checklist[].class));
        }
    }

    public List<Checklist> lists() {
        return lists;
    }

    @Transactional(readOnly = true)
    public List<CheckMark> marks(Actor actor, String listCode, UUID personId, UUID centreId, LocalDate day) {
        Checklist list = list(listCode);
        Key key = key(list, personId, centreId, day);
        if (key.person() != null) {
            if (!key.person().equals(actor.personId()) && !runsABranchOf(actor, key.person())) {
                access.require(actor, Permission.ORG_GOLIVE_MANAGE, Scope.tenant(actor.tenantId()), "setup.checklist.read", "checklist", listCode);
            }
        } else if (key.centre() != null) {
            access.require(actor, Permission.ORG_CENTRE_READ, Scope.centre(key.centre()), "setup.checklist.read", "checklist", listCode);
        } else {
            access.requireAnywhere(actor, Permission.ORG_GOLIVE_MANAGE, "setup.checklist.read", "checklist");
        }
        return jdbc.sql("select m.item_code, m.status, m.note, " + NAME_OF_USER + """
                 as by_name, m.marked_at from setup.check_mark m where m.list_code = :l and m.person_id is not distinct from :p
                  and m.centre_id is not distinct from :c and m.day is not distinct from :d
                """).param("l", listCode).param("p", key.person(), java.sql.Types.OTHER).param("c", key.centre(), java.sql.Types.OTHER)
                .param("d", key.day(), java.sql.Types.DATE).query(CheckMark.class).list();
    }

    @Transactional
    public List<CheckMark> mark(Actor actor, String listCode, ChecklistModels.SetCheckMark cmd) {
        Checklist list = list(listCode);
        boolean trained = "PERSON".equals(list.scope()) && TRAINED.equals(cmd.itemCode());
        if (!trained && list.items().stream().noneMatch(i -> i.code().equals(cmd.itemCode()))) {
            throw new NotFoundException("This point is not on the list");
        }
        Key key = key(list, cmd.personId(), cmd.centreId(), cmd.day());
        Scope scope = key.centre() == null ? Scope.tenant(actor.tenantId()) : Scope.centre(key.centre());
        if (key.person() != null) {
            boolean own = key.person().equals(actor.personId());
            if ((trained || !own) && !runsABranchOf(actor, key.person())) {
                access.require(actor, Permission.ORG_GOLIVE_MANAGE, scope, "setup.checklist.mark", "checklist", listCode);
            }
        } else if (key.centre() != null) {
            access.require(actor, Permission.ORG_GOLIVE_MANAGE, scope, "setup.checklist.mark", "checklist", listCode);
        } else {
            access.requireAnywhere(actor, Permission.ORG_GOLIVE_MANAGE, "setup.checklist.mark", "checklist");
        }
        if ("PROBLEM".equals(cmd.status()) && (cmd.note() == null || cmd.note().isBlank())) {
            throw new RuleViolationException("setup.checklist.note", "Write what is wrong");
        }
        jdbc.sql("""
                delete from setup.check_mark where list_code = :l and item_code = :i and person_id is not distinct from :p
                  and centre_id is not distinct from :c and day is not distinct from :d
                """).param("l", listCode).param("i", cmd.itemCode()).param("p", key.person(), java.sql.Types.OTHER)
                .param("c", key.centre(), java.sql.Types.OTHER).param("d", key.day(), java.sql.Types.DATE).update();
        if (!"OPEN".equals(cmd.status())) {
            jdbc.sql("""
                    insert into setup.check_mark (tenant_id, list_code, item_code, person_id, centre_id, day, status, note, marked_by)
                    values (:t, :l, :i, :p, :c, :d, :s, :n, :by)
                    on conflict (tenant_id, list_code, item_code, person_id, centre_id, day) do nothing
                    """).param("t", actor.tenantId()).param("l", listCode).param("i", cmd.itemCode()).param("p", key.person(), java.sql.Types.OTHER)
                    .param("c", key.centre(), java.sql.Types.OTHER).param("d", key.day(), java.sql.Types.DATE).param("s", cmd.status())
                    .param("n", cmd.note() == null || cmd.note().isBlank() ? null : cmd.note().trim()).param("by", actor.userId()).update();
        }
        Map<String, Object> details = new HashMap<>();
        details.put("list", listCode);
        details.put("item", cmd.itemCode());
        details.put("status", cmd.status());
        if (key.person() != null) {
            details.put("person", key.person().toString());
        }
        audit.record(AuditEntry.success(actor, "setup.checklist.mark", "checklist", listCode, scope, details));
        return marks(actor, listCode, key.person(), key.centre(), key.day());
    }

    /** My own training. */
    @Transactional(readOnly = true)
    public List<Training> mine(Actor actor) {
        return training("ra.user_id = :x", actor.userId());
    }

    /** Everybody who works at one branch. */
    @Transactional(readOnly = true)
    public List<Training> ofBranch(Actor actor, UUID centreId) {
        access.require(actor, Permission.ORG_GOLIVE_MANAGE, Scope.centre(centreId), "setup.training.read", "training", null);
        return training("ra.scope_id = :x", centreId);
    }

    private List<Training> training(String where, UUID x) {
        record Row(UUID person, String name, String username, String role) {
        }
        List<Training> result = new ArrayList<>();
        List<Row> rows = jdbc.sql("""
                select distinct u.person_id, trim(p.given_name || ' ' || p.family_name) as name, u.username, r.code
                from iam.role_assignment ra join iam.user_account u on u.id = ra.user_id join workforce.person p on p.id = u.person_id
                join iam.role r on r.id = ra.role_id
                where ra.kind = 'ACCESS' and ra.status = 'ACTIVE' and ra.scope_type = 'CENTRE' and u.status = 'ACTIVE'
                  and (ra.valid_to is null or ra.valid_to >= current_date) and """ + " " + where + " order by name").param("x", x)
                .query((rs, i) -> new Row(rs.getObject("person_id", UUID.class), rs.getString("name"), rs.getString("username"), rs.getString("code"))).list();
        for (Row row : rows) {
            for (Checklist list : lists) {
                if (!"PERSON".equals(list.scope()) || !list.roles().contains(row.role())
                        || result.stream().anyMatch(t -> t.personId().equals(row.person()) && t.checklistCode().equals(list.code()))) {
                    continue;
                }
                List<CheckMark> marks = jdbc.sql("select m.item_code, m.status, m.note, " + NAME_OF_USER
                        + " as by_name, m.marked_at from setup.check_mark m where m.list_code = :l and m.person_id = :p and m.status = 'DONE'")
                        .param("l", list.code()).param("p", row.person()).query(CheckMark.class).list();
                CheckMark trained = marks.stream().filter(m -> TRAINED.equals(m.itemCode())).findFirst().orElse(null);
                int done = (int) list.items().stream().filter(i -> marks.stream().anyMatch(m -> m.itemCode().equals(i.code()))).count();
                OffsetDateTime at = trained == null ? null : trained.markedAt();
                result.add(new Training(row.person(), row.name(), row.username(), list.code(), list.title(), done, list.items().size(), trained != null,
                        trained == null ? null : trained.byName(), at));
            }
        }
        return result;
    }

    private record Key(UUID person, UUID centre, LocalDate day) {
    }

    private static Key key(Checklist list, UUID person, UUID centre, LocalDate day) {
        Key key = switch (list.scope()) {
            case "PERSON" -> new Key(person, null, null);
            case "CENTRE" -> new Key(null, centre, null);
            case "CENTRE_DAY" -> new Key(null, centre, day);
            default -> new Key(null, null, null);
        };
        if ("PERSON".equals(list.scope()) && person == null || list.scope().startsWith("CENTRE") && centre == null
                || "CENTRE_DAY".equals(list.scope()) && day == null) {
            throw new RuleViolationException("setup.checklist.key", "Choose the person, branch or day first");
        }
        return key;
    }

    private boolean runsABranchOf(Actor actor, UUID person) {
        var centres = access.centresWhere(actor, Permission.ORG_GOLIVE_MANAGE);
        return !centres.isEmpty() && jdbc.sql("""
                select exists (select 1 from iam.role_assignment ra join iam.user_account u on u.id = ra.user_id
                               where u.person_id = :p and ra.kind = 'ACCESS' and ra.status = 'ACTIVE' and ra.scope_type = 'CENTRE' and ra.scope_id in (:c))
                """).param("p", person).param("c", new ArrayList<>(centres)).query(Boolean.class).single();
    }

    private Checklist list(String code) {
        return lists.stream().filter(l -> l.code().equals(code)).findFirst().orElseThrow(() -> new NotFoundException("Checklist not found"));
    }
}
