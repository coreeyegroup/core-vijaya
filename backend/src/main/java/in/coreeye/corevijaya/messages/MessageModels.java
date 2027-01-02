package in.coreeye.corevijaya.messages;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response shapes of reminders. */
public final class MessageModels {

    private MessageModels() {
    }

    /** {@code consent}: YES, NO or NOT_ASKED. {@code text} is ready to send. */
    public record Reminder(String kind, UUID sourceRef, UUID patientId, String patientUhid, String patientName, String mobile, LocalDate date, LocalTime time,
                           String consent, String text, String lastChannel, OffsetDateTime lastSentAt) {
    }

    public record MarkSent(@NotBlank @Pattern(regexp = "APPOINTMENT|FOLLOW_UP") String kind, @NotNull UUID sourceRef,
                           @NotBlank @Pattern(regexp = "WHATSAPP|SMS|CALL") String channel) {
    }

    /** Words in braces are filled in: {name}, {date}, {time}, {branch}, {phone}. */
    public record MessageTemplate(@NotBlank @Pattern(regexp = "APPOINTMENT|FOLLOW_UP") String kind, @NotBlank @Size(min = 10, max = 600) String body) {
    }
}
