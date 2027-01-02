package in.coreeye.corevijaya.inventory;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import in.coreeye.corevijaya.audit.AuditEntry;
import in.coreeye.corevijaya.audit.AuditLog;
import in.coreeye.corevijaya.inventory.PurchaseModels.PurchaseOrderView;
import in.coreeye.corevijaya.inventory.PurchaseModels.SupplierView;
import in.coreeye.corevijaya.kernel.AccessControl;
import in.coreeye.corevijaya.kernel.Actor;
import in.coreeye.corevijaya.kernel.ConflictException;
import in.coreeye.corevijaya.kernel.NotFoundException;
import in.coreeye.corevijaya.kernel.Permission;
import in.coreeye.corevijaya.kernel.RuleViolationException;
import in.coreeye.corevijaya.kernel.Scope;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Who supplies us, and what was ordered. The person who writes an order never approves it (ADR-0025). */
@Service
public class PurchaseService {

    private static final String NAME = "(select trim(p.given_name || ' ' || p.family_name) from iam.user_account u join workforce.person p on p.id = u.person_id where u.id = %s)";

    private final JdbcClient jdbc;
    private final AccessControl access;
    private final AuditLog audit;
    private final StockLedger stock;

    PurchaseService(JdbcClient jdbc, AccessControl access, AuditLog audit, StockLedger stock) {
        this.jdbc = jdbc;
        this.access = access;
        this.audit = audit;
        this.stock = stock;
    }

    @Transactional(readOnly = true)
    public List<SupplierView> suppliers(Actor actor) {
        access.requireAnywhere(actor, Permission.INVENTORY_READ, "inventory.supplier.list", "supplier");
        return jdbc.sql(SUPPLIER + " order by status, lower(name)").query(SupplierView.class).list();
    }

    private static final String SUPPLIER = "select id, name, phone, email, address, gstin, drug_licence, status, version from inventory.supplier";

    @Transactional
    public SupplierView saveSupplier(Actor actor, UUID id, PurchaseModels.SaveSupplier cmd) {
        access.requireAnywhere(actor, Permission.INVENTORY_PURCHASE_REQUEST, "inventory.supplier.save", "supplier");
        UUID saved;
        try {
            var sql = jdbc.sql(id == null ? """
                    insert into inventory.supplier (tenant_id, name, phone, email, address, gstin, drug_licence, status)
                    values (:t, :name, :phone, :email, :address, :gstin, :dl, :status) returning id""" : """
                    update inventory.supplier set name = :name, phone = :phone, email = :email, address = :address, gstin = :gstin, drug_licence = :dl,
                        status = :status, version = version + 1 where id = :id and version = :v returning id""")
                    .param("name", cmd.name().trim()).param("phone", blank(cmd.phone())).param("email", blank(cmd.email())).param("address", blank(cmd.address()))
                    .param("gstin", blank(cmd.gstin())).param("dl", blank(cmd.drugLicence())).param("status", cmd.status());
            sql = id == null ? sql.param("t", actor.tenantId()) : sql.param("id", id).param("v", cmd.expectedVersion());
            saved = sql.query(UUID.class).optional().orElseThrow(() -> new ConflictException("inventory.supplier.changed", "Someone else changed this supplier. Reload and try again."));
        } catch (DuplicateKeyException e) {
            throw new ConflictException("inventory.supplier.duplicate", "A supplier with this name is already on the list");
        }
        audit.record(AuditEntry.success(actor, "inventory.supplier.save", "supplier", saved, null, Map.of("name", cmd.name(), "status", cmd.status())));
        return jdbc.sql(SUPPLIER + " where id = :id").param("id", saved).query(SupplierView.class).single();
    }

    @Transactional
    public PurchaseOrderView order(Actor actor, PurchaseModels.CreatePurchaseOrder cmd) {
        StockLedger.StoreRef store = stock.store(cmd.storeId()).filter(s -> "ACTIVE".equals(s.status())).orElseThrow(() -> new NotFoundException("Store not found"));
        Scope scope = Scope.centre(store.centreId());
        access.require(actor, Permission.INVENTORY_PURCHASE_REQUEST, scope, "inventory.purchase.request", "store", store.id().toString());
        if (jdbc.sql("select count(*) from inventory.supplier where id = :s and status = 'ACTIVE'").param("s", cmd.supplierId()).query(Integer.class).single() == 0) {
            throw new NotFoundException("Supplier not found");
        }
        BigDecimal total = BigDecimal.ZERO;
        Set<UUID> seen = new HashSet<>();
        for (var l : cmd.lines()) {
            var item = stock.item(l.itemId()).orElseThrow(() -> new NotFoundException("Item not found"));
            if (!"ACTIVE".equals(item.status()) || !seen.add(item.id())) {
                throw new RuleViolationException("inventory.purchase.line", item.name() + " is retired or listed twice");
            }
            total = total.add(l.unitCost().multiply(BigDecimal.valueOf(l.quantity())));
        }
        String no = stock.nextNumber(actor, store.centreId(), "PO");
        UUID id = jdbc.sql("""
                insert into inventory.purchase_order (tenant_id, centre_id, store_id, supplier_id, order_no, note, total_cost, requested_by)
                values (:t, :c, :s, :sup, :no, :note, :total, :by) returning id""").param("t", actor.tenantId()).param("c", store.centreId())
                .param("s", store.id()).param("sup", cmd.supplierId()).param("no", no).param("note", blank(cmd.note())).param("total", total)
                .param("by", actor.userId()).query(UUID.class).single();
        for (var l : cmd.lines()) {
            jdbc.sql("insert into inventory.purchase_order_line (tenant_id, order_id, item_id, quantity, unit_cost) values (:t, :o, :i, :q, :c)")
                    .param("t", actor.tenantId()).param("o", id).param("i", l.itemId()).param("q", l.quantity()).param("c", l.unitCost()).update();
        }
        audit.record(AuditEntry.success(actor, "inventory.purchase.request", "purchase_order", id, scope, Map.of("orderNo", no, "total", total.toPlainString())));
        return view(id);
    }

    @Transactional
    public PurchaseOrderView decide(Actor actor, UUID orderId, PurchaseModels.DecidePurchaseOrder cmd) {
        PurchaseOrderView o = view(orderId);
        Scope scope = Scope.centre(o.centreId());
        access.require(actor, Permission.INVENTORY_PURCHASE_APPROVE, scope, "inventory.purchase.decide", "purchase_order", orderId.toString());
        if (jdbc.sql("select requested_by from inventory.purchase_order where id = :o").param("o", orderId).query(UUID.class).single().equals(actor.userId())) {
            throw new RuleViolationException("inventory.purchase.self", "Somebody else must approve an order that you wrote");
        }
        if (!cmd.approve() && blank(cmd.note()) == null) {
            throw new RuleViolationException("inventory.purchase.note", "Write why the order is refused");
        }
        change(orderId, "PENDING", cmd.approve() ? "APPROVED" : "REJECTED", actor, blank(cmd.note()), cmd.expectedVersion());
        audit.record(AuditEntry.success(actor, "inventory.purchase.decide", "purchase_order", orderId, scope, Map.of("orderNo", o.orderNo(), "approved", cmd.approve())));
        return view(orderId);
    }

    /** An order nothing was received on yet. */
    @Transactional
    public PurchaseOrderView cancel(Actor actor, UUID orderId, int expectedVersion) {
        PurchaseOrderView o = view(orderId);
        Scope scope = Scope.centre(o.centreId());
        access.require(actor, Permission.INVENTORY_PURCHASE_REQUEST, scope, "inventory.purchase.cancel", "purchase_order", orderId.toString());
        if (!List.of("PENDING", "APPROVED").contains(o.status())) {
            throw new RuleViolationException("inventory.purchase.cancel", "This order can no longer be cancelled");
        }
        change(orderId, o.status(), "CANCELLED", null, null, expectedVersion);
        audit.record(AuditEntry.success(actor, "inventory.purchase.cancel", "purchase_order", orderId, scope, Map.of("orderNo", o.orderNo())));
        return view(orderId);
    }

    private void change(UUID order, String from, String to, Actor decider, String note, int version) {
        int n = jdbc.sql("""
                update inventory.purchase_order set status = :to, version = version + 1, decided_by = coalesce(:by, decided_by),
                    decided_at = case when cast(:by as uuid) is null then decided_at else now() end, decision_note = coalesce(:note, decision_note)
                where id = :o and status = :from and version = :v""").param("to", to).param("by", decider == null ? null : decider.userId(), java.sql.Types.OTHER)
                .param("note", note).param("o", order).param("from", from).param("v", version).update();
        if (n == 0) {
            throw new ConflictException("inventory.purchase.changed", "Someone else changed this order. Reload and try again.");
        }
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderView> orders(Actor actor, UUID centreId) {
        access.require(actor, Permission.INVENTORY_READ, Scope.centre(centreId), "inventory.purchase.list", "centre", centreId.toString());
        return rows("o.centre_id = :x", centreId);
    }

    private PurchaseOrderView view(UUID id) {
        return rows("o.id = :x", id).stream().findFirst().orElseThrow(() -> new NotFoundException("Purchase order not found"));
    }

    private List<PurchaseOrderView> rows(String where, UUID x) {
        return jdbc.sql("""
                select o.*, st.name as store_name, su.name as supplier_name, %s as requested_name, %s as decided_name
                from inventory.purchase_order o join inventory.store st on st.id = o.store_id join inventory.supplier su on su.id = o.supplier_id
                where %s order by o.requested_at desc limit 200""".formatted(NAME.formatted("o.requested_by"), NAME.formatted("o.decided_by"), where))
                .param("x", x).query((rs, i) -> new PurchaseOrderView(rs.getObject("id", UUID.class), rs.getObject("centre_id", UUID.class), rs.getObject("store_id", UUID.class),
                        rs.getString("store_name"), rs.getObject("supplier_id", UUID.class), rs.getString("supplier_name"), rs.getString("order_no"), rs.getString("status"),
                        rs.getString("note"), rs.getBigDecimal("total_cost"), rs.getString("requested_name"), instant(rs, "requested_at"), rs.getString("decided_name"),
                        instant(rs, "decided_at"), rs.getString("decision_note"), rs.getInt("version"), List.of())).list().stream()
                .map(o -> new PurchaseOrderView(o.id(), o.centreId(), o.storeId(), o.storeName(), o.supplierId(), o.supplierName(), o.orderNo(), o.status(), o.note(),
                        o.totalCost(), o.requestedByName(), o.requestedAt(), o.decidedByName(), o.decidedAt(), o.decisionNote(), o.version(), jdbc.sql("""
                        select l.item_id, i.code as item_code, i.name as item_name, i.unit, l.quantity, l.received_qty, l.unit_cost
                        from inventory.purchase_order_line l join inventory.item i on i.id = l.item_id where l.order_id = :o order by i.name""")
                        .param("o", o.id()).query(PurchaseModels.PurchaseLineView.class).list())).toList();
    }

    private static java.time.Instant instant(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        java.sql.Timestamp t = rs.getTimestamp(column);
        return t == null ? null : t.toInstant();
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
