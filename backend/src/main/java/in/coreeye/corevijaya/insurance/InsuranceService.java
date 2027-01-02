package in.coreeye.corevijaya.insurance;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.insurance.InsuranceModels.ClaimDetail;
import in.coreeye.corevijaya.insurance.InsuranceModels.ClaimView;
import in.coreeye.corevijaya.insurance.InsuranceModels.PayerView;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.ConflictException;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.Scope;
import in.coreeye.corevijaya.patient.PatientDirectory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Follows each claim: where it is, what was approved and paid, and when somebody must act. */
@Service
public class InsuranceService {

    /** From a status to the ones that can follow. Ended claims stay as they are. */
    private static final Map<String, Set<String>> NEXT = Map.of(
            "PREAUTH_SENT", Set.of("QUERY", "PREAUTH_APPROVED", "PREAUTH_REFUSED", "CANCELLED"),
            "QUERY", Set.of("PREAUTH_SENT", "PREAUTH_APPROVED", "PREAUTH_REFUSED", "CLAIM_SENT", "SETTLED", "REFUSED", "CANCELLED"),
            "PREAUTH_APPROVED", Set.of("PREAUTH_SENT", "CLAIM_SENT", "CANCELLED"),
            "PREAUTH_REFUSED", Set.of("PREAUTH_SENT", "CANCELLED"),
            "CLAIM_SENT", Set.of("QUERY", "SETTLED", "REFUSED", "CANCELLED"),
            "REFUSED", Set.of("CLAIM_SENT"));

    private static final String PAYER = "select id, name, kind, contact, status, version from insurance.payer";

    private final JdbcClient jdbc;
    private final AccessControl access;
    private final AuditLog audit;
    private final PatientDirectory patients;

    InsuranceService(JdbcClient jdbc, AccessControl access, AuditLog audit, PatientDirectory patients) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.patients = patients;
    }

    @Transactional(readOnly = true)
    public List<PayerView> payers(Actor actor) {
        access.requireAnywhere(actor, Permission.INSURANCE_READ, "insurance.payer.list", "payer");
        return jdbc.sql(PAYER + " order by status, lower(name)").query(PayerView.class).list();
    }

    @Transactional
    public PayerView savePayer(Actor actor, UUID id, InsuranceModels.SavePayer cmd) {
        access.requireAnywhere(actor, Permission.INSURANCE_MANAGE, "insurance.payer.save", "payer");
        // The list of payers is shared with real work, so it does not change during practice.
        if (jdbc.sql("select org.practising()").query(Boolean.class).single()) {
            throw new RuleViolationException("insurance.payer.practice", "The list of insurers is real. Change it with your own login, not while you practise");
        }
        UUID saved;
        try {
            var sql = jdbc.sql(id == null ? "insert into insurance.payer (tenant_id, name, kind, contact, status) values (:t, :n, :k, :c, :s) returning id"
                    : "update insurance.payer set name = :n, kind = :k, contact = :c, status = :s, version = version + 1 where id = :id and version = :v returning id")
                    .param("n", cmd.name().trim()).param("k", cmd.kind()).param("c", blank(cmd.contact())).param("s", cmd.status());
            sql = id == null ? sql.param("t", actor.tenantId()) : sql.param("id", id).param("v", cmd.expectedVersion());
            saved = sql.query(UUID.class).optional().orElseThrow(() -> new ConflictException("insurance.payer.changed", "Someone else changed this payer. Reload and try again."));
        } catch (DuplicateKeyException e) {
            throw new ConflictException("insurance.payer.duplicate", "This payer is already on the list");
        }
        audit.record(AuditEntry.success(actor, "insurance.payer.save", "payer", saved, null, Map.of("name", cmd.name(), "status", cmd.status())));
        return jdbc.sql(PAYER + " where id = :id").param("id", saved).query(PayerView.class).single();
    }

    @Transactional(readOnly = true)
    public List<ClaimView> claims(Actor actor, UUID centreId) {
        access.require(actor, Permission.INSURANCE_READ, Scope.centre(centreId), "insurance.claim.list", "centre", centreId.toString());
        return rows("c.centre_id = :x order by (c.act_on is null), c.act_on, c.updated_at desc limit 500", centreId);
    }

    @Transactional(readOnly = true)
    public ClaimDetail claim(Actor actor, UUID claimId) {
        ClaimView c = row(claimId);
        access.require(actor, Permission.INSURANCE_READ, Scope.centre(c.centreId()), "insurance.claim.read", "claim", claimId.toString());
        return new ClaimDetail(c, jdbc.sql("""
                select e.status, e.amount, e.note, (select trim(p.given_name || ' ' || p.family_name) from iam.user_account u join workforce.person p on p.id = u.person_id
                  where u.id = e.by_user) as by_name, e.at from insurance.claim_event e where e.claim_id = :c order by e.at, e.id""")
                .param("c", claimId).query(InsuranceModels.ClaimEventView.class).list());
    }

    @Transactional
    public ClaimDetail start(Actor actor, UUID centreId, InsuranceModels.StartClaim cmd) {
        Scope scope = Scope.centre(centreId);
        access.require(actor, Permission.INSURANCE_MANAGE, scope, "insurance.claim.start", "centre", centreId.toString());
        patients.patient(cmd.patientId()).filter(p -> "ACTIVE".equals(p.status())).orElseThrow(() -> new NotFoundException("Patient not found"));
        if (jdbc.sql("select count(*) from insurance.payer where id = :p and status = 'ACTIVE'").param("p", cmd.payerId()).query(Integer.class).single() == 0) {
            throw new NotFoundException("Choose an insurer from the list");
        }
        requireBill(cmd.billId(), cmd.patientId());
        UUID id = jdbc.sql("""
                insert into insurance.claim (tenant_id, centre_id, patient_id, bill_ref, payer_id, policy_no, claim_no, treatment, status, asked_amount, act_on)
                values (:t, :c, :p, :b, :payer, :pol, :no, :tr, :s, :a, :on) returning id""").param("t", actor.tenantId()).param("c", centreId)
                .param("p", cmd.patientId()).param("b", cmd.billId(), java.sql.Types.OTHER).param("payer", cmd.payerId()).param("pol", blank(cmd.policyNo()))
                .param("no", blank(cmd.claimNo())).param("tr", cmd.treatment().trim()).param("s", cmd.status()).param("a", cmd.askedAmount())
                .param("on", cmd.actOn(), java.sql.Types.DATE).query(UUID.class).single();
        event(actor, id, cmd.status(), cmd.askedAmount(), cmd.note());
        audit.record(AuditEntry.success(actor, "insurance.claim.start", "claim", id, scope, Map.of("status", cmd.status())));
        return claim(actor, id);
    }

    @Transactional
    public ClaimDetail move(Actor actor, UUID claimId, InsuranceModels.MoveClaim cmd) {
        ClaimView c = row(claimId);
        Scope scope = Scope.centre(c.centreId());
        access.require(actor, Permission.INSURANCE_MANAGE, scope, "insurance.claim.move", "claim", claimId.toString());
        if (!c.status().equals(cmd.status()) && !NEXT.getOrDefault(c.status(), Set.of()).contains(cmd.status())) {
            throw new RuleViolationException("insurance.claim.step", "This step is not possible from here");
        }
        boolean money = Set.of("PREAUTH_APPROVED", "SETTLED").contains(cmd.status());
        if (money && cmd.amount() == null) {
            throw new RuleViolationException("insurance.claim.amount", "Write the amount");
        }
        if (Set.of("QUERY", "PREAUTH_REFUSED", "REFUSED", "CANCELLED").contains(cmd.status()) && blank(cmd.note()) == null) {
            throw new RuleViolationException("insurance.claim.note", "Write what the insurer said");
        }
        requireBill(cmd.billId(), c.patientId());
        boolean ended = Set.of("SETTLED", "CANCELLED").contains(cmd.status());
        int n = jdbc.sql("""
                update insurance.claim set status = :s, claim_no = coalesce(:no, claim_no), bill_ref = coalesce(:b, bill_ref), act_on = :on,
                    approved_amount = case when :s = 'PREAUTH_APPROVED' then :a else approved_amount end,
                    settled_amount = case when :s = 'SETTLED' then :a else settled_amount end, updated_at = now(), version = version + 1
                where id = :id and version = :v""").param("s", cmd.status()).param("no", blank(cmd.claimNo())).param("b", cmd.billId(), java.sql.Types.OTHER)
                .param("on", ended ? null : cmd.actOn(), java.sql.Types.DATE).param("a", cmd.amount(), java.sql.Types.NUMERIC).param("id", claimId)
                .param("v", cmd.expectedVersion()).update();
        if (n == 0) {
            throw new ConflictException("insurance.claim.changed", "Someone else changed this claim. Reload and try again.");
        }
        event(actor, claimId, cmd.status(), money ? cmd.amount() : null, cmd.note());
        audit.record(AuditEntry.success(actor, "insurance.claim.move", "claim", claimId, scope, Map.of("from", c.status(), "to", cmd.status())));
        return claim(actor, claimId);
    }

    private void event(Actor actor, UUID claim, String status, BigDecimal amount, String note) {
        jdbc.sql("insert into insurance.claim_event (tenant_id, claim_id, status, amount, note, by_user) values (:t, :c, :s, :a, :n, :by)")
                .param("t", actor.tenantId()).param("c", claim).param("s", status).param("a", amount, java.sql.Types.NUMERIC).param("n", blank(note))
                .param("by", actor.userId()).update();
    }

    private void requireBill(UUID bill, UUID patient) {
        if (bill != null && jdbc.sql("select count(*) from billing.bill where id = :b and patient_id = :p").param("b", bill).param("p", patient)
                .query(Integer.class).single() == 0) {
            throw new RuleViolationException("insurance.claim.bill", "This bill belongs to another patient");
        }
    }

    private ClaimView row(UUID id) {
        return rows("c.id = :x", id).stream().findFirst().orElseThrow(() -> new NotFoundException("Claim not found"));
    }

    private List<ClaimView> rows(String where, UUID x) {
        return jdbc.sql("""
                select c.id, c.centre_id, c.patient_id, p.uhid as patient_uhid, trim(p.given_name || ' ' || p.family_name) as patient_name, c.payer_id,
                       y.name as payer_name, c.policy_no, c.claim_no, c.treatment, c.status, c.asked_amount, c.approved_amount, c.settled_amount, c.act_on,
                       c.bill_ref, (select b.bill_no from billing.bill b where b.id = c.bill_ref) as bill_no, c.updated_at, c.version
                from insurance.claim c join patient.patient p on p.id = c.patient_id join insurance.payer y on y.id = c.payer_id where\s""" + where)
                .param("x", x).query(ClaimView.class).list();
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
