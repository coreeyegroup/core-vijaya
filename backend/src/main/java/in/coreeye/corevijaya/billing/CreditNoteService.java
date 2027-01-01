package in.coreeye.corevijaya.billing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.billing.BillingModels.BillDetail;
import in.coreeye.corevijaya.billing.BillingModels.BillView;
import in.coreeye.corevijaya.billing.BillingModels.CreditNoteDetail;
import in.coreeye.corevijaya.billing.BillingModels.CreditNoteView;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.BusinessTime;
import in.coreeye.corevijaya.kernel.ConflictException;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.Scope;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lowering a bill after money was taken, in three steps by at least two people: one asks, another approves (the
 * credit note gets its number), and the cashier hands the money back. The bill itself is never rewritten.
 */
@Service
public class CreditNoteService {

    private final JdbcClient jdbc;
    private final AccessControl access;
    private final AuditLog audit;
    private final BillingService billing;

    CreditNoteService(JdbcClient jdbc, AccessControl access, AuditLog audit, BillingService billing) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.billing = billing;
    }

    @Transactional
    public BillDetail request(Actor actor, UUID billId, BillingModels.RequestCreditNote cmd) {
        BillView bill = billing.lockedBill(billId);
        Scope scope = Scope.centre(bill.centreId());
        access.require(actor, Permission.BILLING_CHARGE, scope, "billing.credit-note.request", "bill", billId.toString());
        requireSame(bill, cmd.expectedVersion());
        if ("CANCELLED".equals(bill.status())) {
            throw new RuleViolationException("billing.bill.closed", "Bill " + bill.billNo() + " is cancelled");
        }
        if (bill.paidAmount().signum() == 0) {
            throw new RuleViolationException("billing.credit-note.unpaid", "Nothing was paid on this bill; remove the charge or cancel the bill instead");
        }
        if ("PENDING".equals(bill.discountStatus())) {
            throw new RuleViolationException("billing.discount-pending", "A discount is waiting for approval; decide it first");
        }
        BigDecimal amount = BillingService.money(cmd.amount());
        requireWithin(bill, amount);
        boolean waiting = jdbc.sql("select exists(select 1 from billing.credit_note where bill_id = :b and status = 'REQUESTED')")
                .param("b", billId).query(Boolean.class).single();
        if (waiting) {
            throw new ConflictException("billing.credit-note.waiting", "A refund request for this bill is already waiting for approval");
        }
        UUID id = jdbc.sql("""
                insert into billing.credit_note (tenant_id, centre_id, bill_id, amount, reason, requested_by)
                values (:t, :c, :b, :a, :r, :by) returning id
                """).param("t", actor.tenantId()).param("c", bill.centreId()).param("b", billId).param("a", amount)
                .param("r", cmd.reason().trim()).param("by", actor.userId()).query(UUID.class).single();
        audit.record(AuditEntry.success(actor, "billing.credit-note.request", "credit_note", id, scope,
                Map.of("billNo", bill.billNo(), "amount", amount.toPlainString(), "reason", cmd.reason())));
        return billing.detailRow(billId);
    }

    @Transactional
    public CreditNoteView decide(Actor actor, UUID creditNoteId, BillingModels.DecideCreditNote cmd) {
        CreditNoteView note = row(creditNoteId);
        BillView bill = billing.lockedBill(note.billId());
        note = row(creditNoteId); // again, now that nobody else can change it
        Scope scope = Scope.centre(note.centreId());
        access.require(actor, Permission.BILLING_DISCOUNT_APPROVE, scope, "billing.credit-note.decide", "credit_note", creditNoteId.toString());
        if (!"REQUESTED".equals(note.status())) {
            throw new RuleViolationException("billing.credit-note.decided", "This request has already been decided");
        }
        UUID requestedBy = jdbc.sql("select requested_by from billing.credit_note where id = :id").param("id", creditNoteId).query(UUID.class).single();
        if (actor.userId().equals(requestedBy)) {
            throw new RuleViolationException("billing.credit-note.self-approval", "You cannot decide a refund you requested");
        }
        String number = null;
        LocalDate today = BusinessTime.today();
        if (cmd.approve()) {
            requireWithin(bill, note.amount());
            number = billing.nextNumber(actor, note.centreId(), "C", today);
        }
        jdbc.sql("""
                update billing.credit_note set status = :s, credit_note_no = :no, issue_date = :d, decided_by = :by, decided_at = now(),
                    decision_note = :n where id = :id
                """).param("s", cmd.approve() ? "APPROVED" : "REJECTED").param("no", number).param("d", cmd.approve() ? today : null)
                .param("by", actor.userId()).param("n", BillingService.blank(cmd.note())).param("id", creditNoteId).update();
        if (cmd.approve()) {
            // Both in one statement: the amount payable may not fall below zero or out of step with the credit.
            jdbc.sql("""
                    update billing.bill set credited_amount = credited_amount + :a, net_amount = net_amount - :a, version = version + 1
                    where id = :b""").param("a", note.amount()).param("b", note.billId()).update();
            billing.recompute(note.billId());
        }
        Map<String, Object> details = new HashMap<>(Map.of("billNo", bill.billNo(), "amount", note.amount().toPlainString()));
        if (number != null) {
            details.put("creditNoteNo", number);
        }
        audit.record(AuditEntry.success(actor, cmd.approve() ? "billing.credit-note.approve" : "billing.credit-note.reject", "credit_note",
                creditNoteId, scope, details));
        return row(creditNoteId);
    }

    /** Hands back what was paid beyond the amount now payable. Posted today, as it leaves today's cash drawer. */
    @Transactional
    public BillDetail refund(Actor actor, UUID billId, BillingModels.GiveRefund cmd) {
        BillView bill = billing.lockedBill(billId);
        Scope scope = Scope.centre(bill.centreId());
        access.require(actor, Permission.BILLING_COLLECT, scope, "billing.payment.refund", "bill", billId.toString());
        requireSame(bill, cmd.expectedVersion());
        BigDecimal due = bill.balance().negate();
        BigDecimal amount = BillingService.money(cmd.amount());
        if (due.signum() <= 0) {
            throw new RuleViolationException("billing.refund.none", "Nothing is to be returned on this bill; a refund must be approved first");
        }
        if (amount.compareTo(due) > 0) {
            throw new RuleViolationException("billing.refund.too-large", "Only ₹" + due + " is to be returned on this bill");
        }
        String reference = BillingService.blank(cmd.reference());
        if (!"CASH".equals(cmd.mode()) && reference == null) {
            throw new RuleViolationException("billing.payment.reference", "Enter the transaction or approval reference for " + cmd.mode());
        }
        UUID paymentId = jdbc.sql("""
                insert into billing.payment (tenant_id, centre_id, bill_id, business_date, mode, amount, reference, received_by, refund)
                values (:t, :c, :b, :d, :m, :a, :r, :by, true) returning id
                """).param("t", actor.tenantId()).param("c", bill.centreId()).param("b", billId).param("d", BusinessTime.today())
                .param("m", cmd.mode()).param("a", amount.negate()).param("r", reference).param("by", actor.userId())
                .query(UUID.class).single();
        jdbc.sql("update billing.bill set paid_amount = paid_amount - :a, version = version + 1 where id = :id")
                .param("a", amount).param("id", billId).update();
        audit.record(AuditEntry.success(actor, "billing.payment.refund", "bill", billId, scope,
                Map.of("billNo", bill.billNo(), "mode", cmd.mode(), "amount", amount.toPlainString(), "paymentId", paymentId.toString())));
        return billing.detailRow(billId);
    }

    @Transactional(readOnly = true)
    public CreditNoteDetail view(Actor actor, UUID creditNoteId) {
        CreditNoteView note = row(creditNoteId);
        access.require(actor, Permission.BILLING_READ, Scope.centre(note.centreId()), "billing.credit-note.view", "credit_note", creditNoteId.toString());
        return new CreditNoteDetail(note, Gst.rows(Gst.sums(billing.detailRow(note.billId()).lines()), note.amount()));
    }

    /** Everything still waiting, and what was decided in the last 90 days. */
    @Transactional(readOnly = true)
    public List<CreditNoteView> list(Actor actor, UUID centreId) {
        access.require(actor, Permission.BILLING_READ, Scope.centre(centreId), "billing.credit-note.list", "credit_note", null);
        return billing.creditNotes(" where n.centre_id = :c and (n.status = 'REQUESTED' or n.requested_at > now() - interval '90 days')",
                Map.of("c", centreId));
    }

    private CreditNoteView row(UUID id) {
        return billing.creditNotes(" where n.id = :id", Map.of("id", id)).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("Credit note not found"));
    }

    private static void requireWithin(BillView bill, BigDecimal amount) {
        if (amount.compareTo(bill.netAmount()) > 0) {
            throw new RuleViolationException("billing.credit-note.too-large", "The bill can be lowered by at most ₹" + bill.netAmount());
        }
    }

    private static void requireSame(BillView bill, int expectedVersion) {
        if (bill.version() != expectedVersion) {
            throw new ConflictException("billing.bill.changed", "Someone else changed this bill. Reload and try again.");
        }
    }
}
