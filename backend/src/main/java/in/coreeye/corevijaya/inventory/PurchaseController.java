package in.coreeye.corevijaya.inventory;

import java.util.List;
import java.util.UUID;

import in.coreeye.corevijaya.kernel.CurrentActor;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Suppliers and purchase orders. */
@RestController
@RequestMapping("/v1")
class PurchaseController {

    private final PurchaseService purchases;
    private final CurrentActor actor;

    PurchaseController(PurchaseService purchases, CurrentActor actor) {
        this.purchases = purchases;
        this.actor = actor;
    }

    @GetMapping("/inventory/suppliers")
    List<PurchaseModels.SupplierView> suppliers() {
        return purchases.suppliers(actor.require());
    }

    @PostMapping("/inventory/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    PurchaseModels.SupplierView createSupplier(@Valid @RequestBody PurchaseModels.SaveSupplier body) {
        return purchases.saveSupplier(actor.require(), null, body);
    }

    @PutMapping("/inventory/suppliers/{supplierId}")
    PurchaseModels.SupplierView updateSupplier(@PathVariable UUID supplierId, @Valid @RequestBody PurchaseModels.SaveSupplier body) {
        return purchases.saveSupplier(actor.require(), supplierId, body);
    }

    @GetMapping("/centres/{centreId}/purchase-orders")
    List<PurchaseModels.PurchaseOrderView> purchaseOrders(@PathVariable UUID centreId) {
        return purchases.orders(actor.require(), centreId);
    }

    @PostMapping("/inventory/purchase-orders")
    @ResponseStatus(HttpStatus.CREATED)
    PurchaseModels.PurchaseOrderView createPurchaseOrder(@Valid @RequestBody PurchaseModels.CreatePurchaseOrder body) {
        return purchases.order(actor.require(), body);
    }

    @PostMapping("/inventory/purchase-orders/{orderId}/decide")
    PurchaseModels.PurchaseOrderView decidePurchaseOrder(@PathVariable UUID orderId, @Valid @RequestBody PurchaseModels.DecidePurchaseOrder body) {
        return purchases.decide(actor.require(), orderId, body);
    }

    @PostMapping("/inventory/purchase-orders/{orderId}/cancel")
    PurchaseModels.PurchaseOrderView cancelPurchaseOrder(@PathVariable UUID orderId, @RequestParam int expectedVersion) {
        return purchases.cancel(actor.require(), orderId, expectedVersion);
    }
}
