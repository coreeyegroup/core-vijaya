package in.coreeye.corevijaya.workforce;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class WorkforceModels {

    private WorkforceModels() {
    }

    public record PositionView(UUID id, String code, String title, String category, String grade, String status, int version) {
    }

    public record EstablishmentView(UUID id, UUID positionId, String positionCode, String positionTitle, UUID centreId,
                                    UUID centreDepartmentId, String departmentName, int approvedHeadcount,
                                    int activePostings, LocalDate validFrom, LocalDate validTo, int version) {
    }

    public record PersonView(UUID id, String employeeNo, String givenName, String familyName, String email, boolean demo,
                             String status, int version) {
    }

    public record PostingView(UUID id, UUID personId, UUID establishmentId, UUID centreId, String centreName,
                              String positionTitle, String departmentName, BigDecimal fte, LocalDate validFrom,
                              LocalDate validTo, int version) {
    }

    public record PersonDetail(PersonView person, List<PostingView> postings) {
    }

    public record DefinePosition(@NotBlank @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,39}$") String code,
                                 @NotBlank @Size(max = 200) String title,
                                 @NotBlank @Pattern(regexp = "CLINICAL|NURSING|ALLIED_HEALTH|TECHNICAL|ADMINISTRATIVE|MANAGEMENT|SUPPORT") String category,
                                 @Size(max = 40) String grade) {
    }

    public record Establish(@NotNull UUID positionId, UUID centreDepartmentId,
                            @NotNull @Min(1) @Max(10000) Integer approvedHeadcount, LocalDate validFrom) {
    }

    public record CreatePerson(@NotBlank @Size(max = 100) String givenName, @NotBlank @Size(max = 100) String familyName,
                               @NotBlank @Email @Size(max = 200) String email) {
    }

    /**
     * The staff record. {@code privateVisible} false means the address, alternate phone and emergency contact
     * were left out because the reader may see the person but not manage them.
     */
    public record PersonProfile(UUID personId, String employeeNo, String title, String givenName, String familyName, String email,
                                String mobile, String qualification, String specialisation, String registrationNo,
                                String registrationCouncil, LocalDate registrationValidTo, LocalDate joinedOn,
                                String alternatePhone, String address, String emergencyContactName, String emergencyContactPhone,
                                boolean privateVisible, boolean editable, int version) {
    }

    /** Every field is saved as sent; an empty field is cleared. */
    public record UpdatePerson(@Size(max = 20) String title, @NotBlank @Size(max = 100) String givenName,
                               @NotBlank @Size(max = 100) String familyName, @NotBlank @Email @Size(max = 200) String email,
                               @Pattern(regexp = "^$|^[0-9+() /-]{6,40}$", message = "must be a phone number") String mobile,
                               @Size(max = 200) String qualification, @Size(max = 200) String specialisation,
                               @Size(max = 60) String registrationNo, @Size(max = 120) String registrationCouncil,
                               LocalDate registrationValidTo, LocalDate joinedOn,
                               @Pattern(regexp = "^$|^[0-9+() /-]{6,40}$", message = "must be a phone number") String alternatePhone,
                               @Size(max = 500) String address, @Size(max = 200) String emergencyContactName,
                               @Pattern(regexp = "^$|^[0-9+() /-]{6,40}$", message = "must be a phone number") String emergencyContactPhone,
                               @NotNull Integer expectedVersion) {
    }

    /** What a person may change on their own record; name, email and professional details are changed by an administrator. */
    public record UpdateMyProfile(@Pattern(regexp = "^$|^[0-9+() /-]{6,40}$", message = "must be a phone number") String mobile,
                                  @Pattern(regexp = "^$|^[0-9+() /-]{6,40}$", message = "must be a phone number") String alternatePhone,
                                  @Size(max = 500) String address, @Size(max = 200) String emergencyContactName,
                                  @Pattern(regexp = "^$|^[0-9+() /-]{6,40}$", message = "must be a phone number") String emergencyContactPhone,
                                  @NotNull Integer expectedVersion) {
    }

    public record AddPosting(@NotNull UUID establishmentId,
                             @DecimalMin(value = "0.01") @DecimalMax(value = "1.00") BigDecimal fte,
                             LocalDate validFrom, LocalDate validTo) {
    }

    public record EndPosting(@NotNull LocalDate validTo, @NotNull Integer expectedVersion) {
    }
}
