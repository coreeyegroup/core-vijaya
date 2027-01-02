package in.coreeye.corevijaya.setup;

import java.util.List;
import java.util.UUID;

import in.coreeye.corevijaya.kernel.CurrentActor;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Opening a branch, the problem list and the branches together. */
@RestController
@RequestMapping("/v1")
class OpeningController {

    private final OpeningService opening;
    private final CurrentActor actor;

    OpeningController(OpeningService opening, CurrentActor actor) {
        this.opening = opening;
        this.actor = actor;
    }

    @GetMapping("/centres/{centreId}/readiness")
    List<OpeningModels.ReadyCheck> readiness(@PathVariable UUID centreId) {
        return opening.readiness(actor.require(), centreId);
    }

    @GetMapping("/centres/{centreId}/problems")
    List<OpeningModels.ProblemView> problems(@PathVariable UUID centreId) {
        return opening.problems(actor.require(), centreId);
    }

    @PostMapping("/centres/{centreId}/problems")
    @ResponseStatus(HttpStatus.CREATED)
    OpeningModels.ProblemView reportProblem(@PathVariable UUID centreId, @Valid @RequestBody OpeningModels.ReportProblem body) {
        return opening.report(actor.require(), centreId, body);
    }

    @PostMapping("/problems/{problemId}/close")
    OpeningModels.ProblemView closeProblem(@PathVariable UUID problemId, @Valid @RequestBody OpeningModels.CloseProblem body) {
        return opening.close(actor.require(), problemId, body);
    }

    @PostMapping("/centres/{centreId}/copy-settings")
    OpeningModels.CopiedSettings copySettings(@PathVariable UUID centreId, @Valid @RequestBody OpeningModels.CopySettings body) {
        return opening.copySettings(actor.require(), centreId, body);
    }

    @GetMapping("/branches-together")
    OpeningModels.BranchesTogether branchesTogether() {
        return opening.together(actor.require());
    }
}
