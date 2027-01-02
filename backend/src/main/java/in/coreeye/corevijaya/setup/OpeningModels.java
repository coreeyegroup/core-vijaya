package in.coreeye.corevijaya.setup;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response shapes of opening a branch. */
public final class OpeningModels {

    private OpeningModels() {
    }

    /** {@code state}: OK, MISSING or LOOK (a person must judge it). {@code link}: the screen where it is corrected. */
    public record ReadyCheck(String code, String title, String state, String detail, String link) {
    }

    public record ProblemView(UUID id, UUID centreId, String title, String details, String urgency, String status, String reportedByName,
                              OffsetDateTime reportedAt, String answer, String closedByName, OffsetDateTime closedAt) {
    }

    public record ReportProblem(@NotBlank @Size(max = 200) String title, @Size(max = 2000) String details,
                                @NotBlank @Pattern(regexp = "STOPS_WORK|SLOWS_WORK|WISH") String urgency) {
    }

    public record CloseProblem(@NotBlank @Size(max = 1000) String answer) {
    }

    /** Copies how one branch works to another: fee timing, printing and sign-out; with {@code prices} also the price list. */
    public record CopySettings(@NotNull UUID fromCentreId, boolean prices) {
    }

    /** {@code pricesSaved} can be taken back under "Data from Excel, Earlier files". */
    public record CopiedSettings(int pricesSaved, int pricesSame, List<String> problems) {
    }

    public record SharedPerson(String name, String username, List<String> jobs) {
    }

    /** One doctor booked at two branches less than an hour apart. */
    public record BookingClash(String doctorName, LocalDate date, LocalTime firstTime, String firstCentre, LocalTime secondTime, String secondCentre) {
    }

    public record BranchesTogether(int patientsSeenAtBoth, int possibleDuplicates, List<SharedPerson> staff, List<BookingClash> clashes) {
    }
}
