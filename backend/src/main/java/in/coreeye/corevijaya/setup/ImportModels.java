package in.coreeye.corevijaya.setup;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response shapes of the data import. */
public final class ImportModels {

    private static final String KINDS = "PRICES|STAFF|PATIENTS";

    private ImportModels() {
    }

    /** One column of a template. {@code aliases}: other headings that mean the same, in lower case. */
    public record ImportColumn(String key, String label, boolean required, String example, List<String> aliases) {
    }

    public record ImportTemplate(String kind, String name, List<ImportColumn> columns) {
    }

    /** {@code line}: the line in the person's own file, so a message leads to the right place. Values by column key. */
    public record ImportRow(@NotNull Integer line, @NotNull Map<String, @Size(max = 500) String> values) {
    }

    /** At most 500 rows per call; the screen sends a longer file in parts. Patients and staff: one branch (staff name theirs in the row). */
    public record CheckImport(@NotBlank @Pattern(regexp = KINDS) String kind, @NotEmpty @Size(max = 20) List<@NotNull UUID> centreIds,
                              @NotEmpty @Size(max = 500) List<@Valid @NotNull ImportRow> rows) {
    }

    /** {@code batchId}: empty for the first part of a file, then the one that the first part returned. */
    public record RunImport(@NotBlank @Pattern(regexp = KINDS) String kind, @NotEmpty @Size(max = 20) List<@NotNull UUID> centreIds,
                            @NotEmpty @Size(max = 500) List<@Valid @NotNull ImportRow> rows, @NotBlank @Size(max = 200) String fileName, UUID batchId) {
    }

    /** {@code status}: NEW, CHANGE, SAME, SKIP (already here) or ERROR. A message with NEW or CHANGE is a hint, not a stop. */
    public record ImportRowResult(int line, String label, String status, String message) {
    }

    /** Shown once, like every first password. */
    public record ImportedLogin(String name, String username, String temporaryPassword) {
    }

    public record ImportDone(UUID batchId, List<ImportRowResult> rows, List<ImportedLogin> logins) {
    }

    public record ImportBatchView(UUID id, String kind, String fileName, String centreNames, int created, int changed, String byName,
                                  OffsetDateTime createdAt, String undoneByName, OffsetDateTime undoneAt) {
    }

    /** {@code kept}: rows that were used or changed since and therefore stay, with the reason. */
    public record ImportUndone(int undone, List<String> kept) {
    }
}
