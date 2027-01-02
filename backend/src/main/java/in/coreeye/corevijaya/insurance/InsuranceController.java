package in.coreeye.corevijaya.insurance;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Insurance claims. */
@RestController
@RequestMapping("/v1")
class InsuranceController {

    private final InsuranceService insurance;
    private final CurrentActor actor;

    InsuranceController(InsuranceService insurance, CurrentActor actor) {
        this.insurance = insurance;
        this.actor = actor;
    }

    @GetMapping("/insurance/payers")
    List<InsuranceModels.PayerView> payers() {
        return insurance.payers(actor.require());
    }

    @PostMapping("/insurance/payers")
    @ResponseStatus(HttpStatus.CREATED)
    InsuranceModels.PayerView createPayer(@Valid @RequestBody InsuranceModels.SavePayer body) {
        return insurance.savePayer(actor.require(), null, body);
    }

    @PutMapping("/insurance/payers/{payerId}")
    InsuranceModels.PayerView updatePayer(@PathVariable UUID payerId, @Valid @RequestBody InsuranceModels.SavePayer body) {
        return insurance.savePayer(actor.require(), payerId, body);
    }

    @GetMapping("/centres/{centreId}/claims")
    List<InsuranceModels.ClaimView> claims(@PathVariable UUID centreId) {
        return insurance.claims(actor.require(), centreId);
    }

    @PostMapping("/centres/{centreId}/claims")
    @ResponseStatus(HttpStatus.CREATED)
    InsuranceModels.ClaimDetail startClaim(@PathVariable UUID centreId, @Valid @RequestBody InsuranceModels.StartClaim body) {
        return insurance.start(actor.require(), centreId, body);
    }

    @GetMapping("/claims/{claimId}")
    InsuranceModels.ClaimDetail claim(@PathVariable UUID claimId) {
        return insurance.claim(actor.require(), claimId);
    }

    @PostMapping("/claims/{claimId}/move")
    InsuranceModels.ClaimDetail moveClaim(@PathVariable UUID claimId, @Valid @RequestBody InsuranceModels.MoveClaim body) {
        return insurance.move(actor.require(), claimId, body);
    }
}
