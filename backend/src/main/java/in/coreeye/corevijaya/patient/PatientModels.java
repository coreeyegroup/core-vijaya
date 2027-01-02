package in.coreeye.corevijaya.patient;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response shapes of the patient API. */
public final class PatientModels {

    private PatientModels() {
    }

    public record PatientView(UUID id, String uhid, String givenName, String familyName, String fullName, String sex,
                              LocalDate birthDate, boolean birthDateEstimated, Integer ageYears, String mobile, String email,
                              String addressLine, String city, String state, String pincode, String abhaNumber,
                              String guardianName, String emergencyContactName, String emergencyContactPhone,
                              UUID registeredCentreId, String registeredCentreName, boolean demo, String status,
                              UUID mergedIntoId, String mergedIntoUhid, String oldNumber, OffsetDateTime createdAt, int version) {
    }

    /** {@code confirmDifferences}: sex or date of birth differ and somebody has checked that it is one person. */
    public record MergePatient(@NotNull UUID duplicateId, @NotBlank @Size(max = 500) String reason, boolean confirmDifferences,
                               @NotNull Integer expectedVersion, @NotNull Integer duplicateVersion) {
    }

    public record ConsentView(UUID id, String kind, boolean granted, String method, String givenBy, String recordedByName,
                              OffsetDateTime recordedAt) {
    }

    public record RecordConsent(@NotBlank @Pattern(regexp = "CARE_AND_RECORDS|MESSAGES") String kind, @NotNull Boolean granted,
                                @NotBlank @Pattern(regexp = "SIGNED_PAPER|VERBAL") String method, @Size(max = 200) String givenBy) {
    }

    /** {@code kind}: ALLERGY, CONDITION (for example asthma) or NONE_KNOWN (asked, and the patient said no). */
    public record AllergyView(UUID id, String kind, String name, String reaction, String notedByName, OffsetDateTime notedAt) {
    }

    public record NoteAllergy(@NotBlank @Pattern(regexp = "ALLERGY|CONDITION|NONE_KNOWN") String kind, @Size(max = 200) String name,
                              @Size(max = 300) String reaction) {
    }

    public record EndAllergy(@NotBlank @Size(max = 300) String reason) {
    }

    public record RegisterPatient(
            @NotNull UUID centreId,
            @NotBlank @Size(max = 100) String givenName,
            @Size(max = 100) String familyName,
            @NotBlank @Pattern(regexp = "FEMALE|MALE|OTHER|UNKNOWN") String sex,
            LocalDate birthDate,
            @Min(0) @Max(120) Integer ageYears,
            @Pattern(regexp = "^[0-9+][0-9 -]{6,19}$", message = "Enter a valid mobile number") String mobile,
            @Email @Size(max = 200) String email,
            @Size(max = 300) String addressLine,
            @Size(max = 100) String city,
            @Size(max = 100) String state,
            @Pattern(regexp = "^[0-9]{6}$", message = "PIN code has 6 digits") String pincode,
            @Pattern(regexp = "^[0-9]{2}-[0-9]{4}-[0-9]{4}-[0-9]{4}$", message = "ABHA number looks like 12-3456-7890-1234") String abhaNumber,
            @Size(max = 200) String guardianName,
            @Size(max = 200) String emergencyContactName,
            @Size(max = 20) String emergencyContactPhone,
            boolean confirmNotDuplicate) {
    }

    /** A patient from the register or program used before. {@code birthDate} may come from an age and is then estimated. */
    public record OldPatient(String oldNumber, String givenName, String familyName, String sex, LocalDate birthDate, boolean birthDateEstimated,
                             String mobile, String addressLine, String city, String pincode, String guardianName) {
    }

    public record UpdatePatient(
            @NotBlank @Size(max = 100) String givenName,
            @Size(max = 100) String familyName,
            @NotBlank @Pattern(regexp = "FEMALE|MALE|OTHER|UNKNOWN") String sex,
            LocalDate birthDate,
            @Min(0) @Max(120) Integer ageYears,
            @Pattern(regexp = "^[0-9+][0-9 -]{6,19}$", message = "Enter a valid mobile number") String mobile,
            @Email @Size(max = 200) String email,
            @Size(max = 300) String addressLine,
            @Size(max = 100) String city,
            @Size(max = 100) String state,
            @Pattern(regexp = "^[0-9]{6}$", message = "PIN code has 6 digits") String pincode,
            @Pattern(regexp = "^[0-9]{2}-[0-9]{4}-[0-9]{4}-[0-9]{4}$", message = "ABHA number looks like 12-3456-7890-1234") String abhaNumber,
            @Size(max = 200) String guardianName,
            @Size(max = 200) String emergencyContactName,
            @Size(max = 20) String emergencyContactPhone,
            @NotNull Integer expectedVersion) {
    }
}
