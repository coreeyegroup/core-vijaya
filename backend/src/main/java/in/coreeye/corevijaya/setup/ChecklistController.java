package in.coreeye.corevijaya.setup;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import in.coreeye.corevijaya.kernel.CurrentActor;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Training and checklists. */
@RestController
@RequestMapping("/v1")
class ChecklistController {

    private final ChecklistService service;
    private final CurrentActor actor;

    ChecklistController(ChecklistService service, CurrentActor actor) {
        this.service = service;
        this.actor = actor;
    }

    @GetMapping("/checklists")
    List<ChecklistModels.Checklist> checklists() {
        actor.require();
        return service.lists();
    }

    @GetMapping("/checklists/{code}/marks")
    List<ChecklistModels.CheckMark> checkMarks(@PathVariable String code, @RequestParam(required = false) UUID personId,
                                               @RequestParam(required = false) UUID centreId, @RequestParam(required = false) LocalDate day) {
        return service.marks(actor.require(), code, personId, centreId, day);
    }

    @PutMapping("/checklists/{code}/marks")
    List<ChecklistModels.CheckMark> setCheckMark(@PathVariable String code, @Valid @RequestBody ChecklistModels.SetCheckMark body) {
        return service.mark(actor.require(), code, body);
    }

    @GetMapping("/training/mine")
    List<ChecklistModels.Training> myTraining() {
        return service.mine(actor.require());
    }

    @GetMapping("/centres/{centreId}/training")
    List<ChecklistModels.Training> branchTraining(@PathVariable UUID centreId) {
        return service.ofBranch(actor.require(), centreId);
    }
}
