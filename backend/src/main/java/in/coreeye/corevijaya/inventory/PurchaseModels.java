package in.coreeye.corevijaya.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Suppliers and purchase orders. */
public final class PurchaseModels {

    private PurchaseModels() {
    }

    public record SupplierView(UUID id, String name, String phone, String email, String address, String gstin, String drugLicence, String status, int version) {
    }

    /** {@code expectedVersion} is empty for a new supplier. */
    public record SaveSupplier(@NotBlank @Size(min = 2, max = 200) String name, @Size(max = 60) String phone, @Size(max = 200) String email,
                               @Size(max = 500) String address,
                               @Pattern(regexp = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$", message = "must be a 15-character GSTIN") String gstin,
                               @Size(max = 60) String drugLicence, @NotBlank @Pattern(regexp = "ACTIVE|RETIRED") String status, Integer expectedVersion) {
    }

    public record PurchaseLineInput(@NotNull UUID itemId, @NotNull @Min(1) @Max(100000) Integer quantity, @NotNull @DecimalMin("0") BigDecimal unitCost) {
    }

    public record CreatePurchaseOrder(@NotNull UUID storeId, @NotNull UUID supplierId, @Size(max = 500) String note,
                              @NotEmpty @Size(max = 200) List<@Valid @NotNull PurchaseLineInput> lines) {
    }

    public record DecidePurchaseOrder(@NotNull Boolean approve, @Size(max = 500) String note, @NotNull Integer expectedVersion) {
    }

    public record PurchaseLineView(UUID itemId, String itemCode, String itemName, String unit, int quantity, int receivedQty, BigDecimal unitCost) {
    }

    public record PurchaseOrderView(UUID id, UUID centreId, UUID storeId, String storeName, UUID supplierId, String supplierName, String orderNo, String status,
                            String note, BigDecimal totalCost, String requestedByName, Instant requestedAt, String decidedByName, Instant decidedAt,
                            String decisionNote, int version, List<PurchaseLineView> lines) {
    }
}
