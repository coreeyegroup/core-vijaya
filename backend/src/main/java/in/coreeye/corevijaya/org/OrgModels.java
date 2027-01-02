package in.coreeye.corevijaya.org;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response shapes of the organisation API. */
public final class OrgModels {

    private OrgModels() {
    }

    public record LegalEntityView(UUID id, String code, String name, String status, int version) {
    }

    public record LevelView(UUID id, String code, String name, int rank, String status, int version) {
    }

    public record NodeView(UUID id, UUID levelId, String levelCode, UUID parentId, String code, String name,
                           String path, String status, int version) {
    }

    public record DepartmentView(UUID id, String code, String name, String category, String status, int version) {
    }

    public record CentreView(UUID id, UUID nodeId, String nodeName, UUID legalEntityId, String legalEntityName,
                             String code, String name, String centreType, String status, OffsetDateTime createdAt,
                             boolean main, int version) {
    }

    public record CentreDepartmentView(UUID id, UUID departmentId, String departmentCode, String departmentName,
                                       String category, String localName, LocalDate validFrom, LocalDate validTo,
                                       int version) {
    }

    public record RetireImpact(UUID centreDepartmentId, int openEstablishments, int activePostings,
                               List<String> blockingReasons) {
    }

    public record CreateLegalEntity(@NotBlank @Size(max = 40) String code, @NotBlank @Size(max = 200) String name) {
    }

    public record CreateLevel(@NotBlank @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,29}$") String code,
                              @NotBlank @Size(max = 100) String name,
                              @NotNull @Min(1) @Max(20) Integer rank) {
    }

    public record CreateNode(@NotNull UUID levelId, UUID parentId, @NotBlank @Size(max = 40) String code,
                             @NotBlank @Size(max = 200) String name) {
    }

    public record CreateDepartment(@NotBlank @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,39}$") String code,
                                   @NotBlank @Size(max = 200) String name,
                                   @NotBlank @Pattern(regexp = "CLINICAL|CLINICAL_SUPPORT|ADMINISTRATIVE|OPERATIONS") String category) {
    }

    public record CreateCentre(@NotNull UUID nodeId, @NotNull UUID legalEntityId,
                               @NotBlank @Size(max = 40) String code, @NotBlank @Size(max = 200) String name,
                               @NotBlank @Size(max = 60) String centreType,
                               List<UUID> departmentIds) {
    }

    /** Contact, address and tax details of a centre, as printed on bills. */
    public record CentreProfile(UUID centreId, String code, String name, boolean main, String legalEntityName, String addressLine1,
                                String addressLine2, String landmark, String city, String state, String pincode, String phone,
                                String mobile, String email, String timings, String gstin, String registrationNo, String paymentTiming,
                                String printNote, boolean deskPrints, int idleMinutes, String tokenPaper, String sheetPaper, int letterheadMm, int version) {
    }

    /** {@code letterheadMm}: height of the clinic's own pre-printed heading; 0 = the program prints the heading. */
    public record PrintSettings(@NotNull @Pattern(regexp = "MM58|MM80|A5|A4") String tokenPaper, @NotNull @Pattern(regexp = "A4|A5") String sheetPaper,
                                @NotNull @Min(0) @Max(90) Integer letterheadMm, @NotNull Integer expectedVersion) {
    }

    /** Every field is saved as sent; an empty field is cleared. Setting {@code main} moves the mark from the previous main centre. */
    public record UpdateCentre(@NotBlank @Size(min = 2, max = 200) String name, @NotNull Boolean main, @Size(max = 200) String addressLine1,
                               @Size(max = 200) String addressLine2, @Size(max = 200) String landmark, @Size(max = 100) String city,
                               @Size(max = 100) String state,
                               @Pattern(regexp = "^$|^[1-9][0-9]{5}$", message = "must be a 6-digit PIN code") String pincode,
                               @Pattern(regexp = "^$|^[0-9+() /-]{6,40}$", message = "must be a phone number") String phone,
                               @Pattern(regexp = "^$|^[0-9+() /-]{6,40}$", message = "must be a phone number") String mobile,
                               @Email @Size(max = 200) String email, @Size(max = 300) String timings,
                               @Pattern(regexp = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$", message = "must be a 15-character GSTIN") String gstin,
                               @Size(max = 60) String registrationNo,
                               @NotNull @Pattern(regexp = "BEFORE_CONSULTATION|AFTER_CONSULTATION") String paymentTiming,
                               @Size(max = 500) String printNote, boolean deskPrints,
                               @NotNull @Min(5) @Max(120) Integer idleMinutes, @NotNull Integer expectedVersion) {
    }

    public record UpdateLegalEntity(@NotBlank @Size(max = 200) String name, @NotNull Integer expectedVersion) {
    }

    public record EnableDepartment(@NotNull UUID departmentId, @Size(max = 200) String localName, LocalDate validFrom) {
    }

    public record RetireDepartment(@NotNull LocalDate validTo, @NotNull Integer expectedVersion) {
    }
}
