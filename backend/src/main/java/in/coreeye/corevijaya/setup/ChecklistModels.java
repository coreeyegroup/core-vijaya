package in.coreeye.corevijaya.setup;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response shapes of training and the checklists. */
public final class ChecklistModels {

    private ChecklistModels() {
    }

    public record ChecklistItem(String code, String section, String title, String how) {
    }

    /**
     * One list of setup/checklists.json. {@code scope}: PERSON (training of one person), CENTRE, CENTRE_DAY or TENANT.
     * {@code roles}: who learns this job. {@code guide}: the one-page guide of the job.
     */
    public record Checklist(String code, String title, String scope, List<String> roles, List<String> guide, List<ChecklistItem> items) {
    }

    public record CheckMark(String itemCode, String status, String note, String byName, OffsetDateTime markedAt) {
    }

    /** {@code status} OPEN takes the tick away. Which of person, branch and day is needed depends on the list. */
    public record SetCheckMark(@NotBlank @Size(max = 60) String itemCode, @NotBlank @Pattern(regexp = "DONE|PROBLEM|OPEN") String status,
                               @Size(max = 500) String note, UUID personId, UUID centreId, LocalDate day) {
    }

    /** One person and one job. {@code trained}: confirmed by somebody who runs the branch. */
    public record Training(UUID personId, String personName, String username, String checklistCode, String jobTitle, int done, int total,
                           boolean trained, String trainedByName, OffsetDateTime trainedAt) {
    }
}
