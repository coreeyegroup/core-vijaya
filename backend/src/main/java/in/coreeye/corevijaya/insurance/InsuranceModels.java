package in.coreeye.corevijaya.insurance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response shapes of insurance claims. */
public final class InsuranceModels {

    private static final String STATUS = "PREAUTH_SENT|QUERY|PREAUTH_APPROVED|PREAUTH_REFUSED|CLAIM_SENT|SETTLED|REFUSED|CANCELLED";

    private InsuranceModels() {
    }

    public record PayerView(UUID id, String name, String kind, String contact, String status, int version) {
    }

    /** {@code expectedVersion} is empty for a new payer. */
    public record SavePayer(@NotBlank @Size(min = 2, max = 200) String name, @NotBlank @Pattern(regexp = "INSURER|TPA|CORPORATE|GOVERNMENT") String kind,
                            @Size(max = 500) String contact, @NotBlank @Pattern(regexp = "ACTIVE|RETIRED") String status, Integer expectedVersion) {
    }

    public record ClaimView(UUID id, UUID centreId, UUID patientId, String patientUhid, String patientName, UUID payerId, String payerName, String policyNo,
                            String claimNo, String treatment, String status, BigDecimal askedAmount, BigDecimal approvedAmount, BigDecimal settledAmount,
                            LocalDate actOn, UUID billRef, String billNo, OffsetDateTime updatedAt, int version) {
    }

    public record ClaimEventView(String status, BigDecimal amount, String note, String byName, OffsetDateTime at) {
    }

    public record ClaimDetail(ClaimView claim, List<ClaimEventView> events) {
    }

    public record StartClaim(@NotNull UUID patientId, @NotNull UUID payerId, UUID billId, @Size(max = 60) String policyNo, @Size(max = 60) String claimNo,
                             @NotBlank @Size(min = 2, max = 300) String treatment, @NotBlank @Pattern(regexp = "PREAUTH_SENT|CLAIM_SENT") String status,
                             @NotNull @DecimalMin("0") @DecimalMax("99999999") BigDecimal askedAmount, LocalDate actOn, @Size(max = 500) String note) {
    }

    /** {@code amount}: approved or settled, as the status says. {@code actOn}: when somebody must look again; empty = not needed. */
    public record MoveClaim(@NotBlank @Pattern(regexp = STATUS) String status, @DecimalMin("0") @DecimalMax("99999999") BigDecimal amount,
                            @Size(max = 60) String claimNo, UUID billId, LocalDate actOn, @Size(max = 500) String note, @NotNull Integer expectedVersion) {
    }
}
