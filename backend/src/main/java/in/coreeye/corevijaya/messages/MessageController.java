package in.coreeye.corevijaya.messages;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import in.coreeye.corevijaya.kernel.CurrentActor;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Reminders to patients. */
@RestController
@RequestMapping("/v1/centres/{centreId}")
class MessageController {

    private final MessageService messages;
    private final CurrentActor actor;

    MessageController(MessageService messages, CurrentActor actor) {
        this.messages = messages;
        this.actor = actor;
    }

    @GetMapping("/reminders")
    List<MessageModels.Reminder> reminders(@PathVariable UUID centreId, @RequestParam LocalDate day) {
        return messages.reminders(actor.require(), centreId, day);
    }

    @PostMapping("/reminders/sent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reminderSent(@PathVariable UUID centreId, @Valid @RequestBody MessageModels.MarkSent body) {
        messages.sent(actor.require(), centreId, body);
    }

    @GetMapping("/message-templates")
    List<MessageModels.MessageTemplate> messageTemplates(@PathVariable UUID centreId) {
        return messages.templates(actor.require(), centreId);
    }

    @PutMapping("/message-templates")
    List<MessageModels.MessageTemplate> saveMessageTemplate(@PathVariable UUID centreId, @Valid @RequestBody MessageModels.MessageTemplate body) {
        return messages.saveTemplate(actor.require(), centreId, body);
    }
}
