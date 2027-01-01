package in.coreeye.corevijaya.iam;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response shapes of the "Staff and access" screen. */
public final class StaffAccessModels {

    private StaffAccessModels() {
    }

    public record Branch(UUID centreId, String code, String name) {
    }

    /** A role the signed-in person may give, and at which branches. */
    public record GivableRole(UUID roleId, String code, String name, List<UUID> centreIds) {
    }

    /** One switched-on role. {@code centreId} is empty for access to a whole area or the whole organisation. */
    public record StaffGrant(UUID roleId, String roleName, UUID centreId, String scopeName, LocalDate validFrom, LocalDate validTo,
                             boolean editable) {
    }

    public record StaffMember(UUID userId, UUID personId, String name, String username, boolean loginActive, boolean editable,
                              String lockedReason, List<StaffGrant> grants) {
    }

    /** What changed. {@code senior}: the role can itself give access (manager, administrator). */
    public record AccessChange(OffsetDateTime at, String byName, String personName, String roleName, String scopeName, boolean on,
                               boolean senior) {
    }

    public record StaffAccess(List<Branch> branches, List<GivableRole> roles, List<StaffMember> staff, List<AccessChange> recent) {
    }

    public record SwitchAccess(@NotNull UUID roleId, @NotNull UUID centreId, @NotNull Boolean on, LocalDate validTo,
                               @Size(max = 500) String reason) {
    }

    public record StaffGrantRequest(@NotNull UUID roleId, @NotNull UUID centreId, LocalDate validTo) {
    }

    /** {@code testLogin}: a made-up person for practice. The login sees only test patients, for ever (ADR-0023). */
    public record AddStaff(@Size(max = 20) String title, @NotBlank @Size(max = 100) String givenName, @NotBlank @Size(max = 100) String familyName,
                           @NotBlank @Email @Size(max = 200) String email,
                           @Pattern(regexp = "^$|^[0-9+() /-]{6,40}$", message = "must be a phone number") String mobile,
                           @Size(max = 60) String registrationNo, @NotEmpty List<@Valid StaffGrantRequest> access,
                           Boolean testLogin) {
    }

    /** For a forgotten password, a lost or changed phone, or both. */
    public record ResetLogin(boolean password, boolean phone, @NotBlank @Size(max = 500) String reason) {
    }

    /** {@code temporaryPassword} is shown once and is empty when only the phone was reset. */
    public record LoginReset(String name, String username, String temporaryPassword, String instructions) {
    }

    /** Off: every branch is switched off and the login is closed (a leaver). On: the login works again; switch branches on next. */
    public record SetStaffLogin(@NotNull Boolean active, @NotBlank @Size(max = 500) String reason) {
    }
}
