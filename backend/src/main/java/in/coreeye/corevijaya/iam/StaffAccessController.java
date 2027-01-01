package in.coreeye.corevijaya.iam;

import java.util.UUID;

import in.coreeye.corevijaya.iam.StaffAccessModels.StaffAccess;
import in.coreeye.corevijaya.iam.StaffAccessModels.StaffMember;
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

/** The "Staff and access" screen: branch switches, new staff in one step, leavers. */
@RestController
@RequestMapping("/v1/staff-access")
class StaffAccessController {

    private final StaffAccessService service;
    private final CurrentActor actor;

    StaffAccessController(StaffAccessService service, CurrentActor actor) {
        this.service = service;
        this.actor = actor;
    }

    @GetMapping
    StaffAccess staffAccess() {
        return service.overview(actor.require());
    }

    @PostMapping("/staff")
    @ResponseStatus(HttpStatus.CREATED)
    IamModels.UserCreated addStaff(@Valid @RequestBody StaffAccessModels.AddStaff body) {
        return service.addStaff(actor.require(), body);
    }

    @PostMapping("/{userId}/switch")
    StaffMember switchStaffAccess(@PathVariable UUID userId, @Valid @RequestBody StaffAccessModels.SwitchAccess body) {
        return service.switchAccess(actor.require(), userId, body);
    }

    @PostMapping("/{userId}/reset")
    StaffAccessModels.LoginReset resetStaffLogin(@PathVariable UUID userId, @Valid @RequestBody StaffAccessModels.ResetLogin body) {
        return service.resetLogin(actor.require(), userId, body);
    }

    @PostMapping("/{userId}/login")
    StaffMember setStaffLogin(@PathVariable UUID userId, @Valid @RequestBody StaffAccessModels.SetStaffLogin body) {
        return service.setLogin(actor.require(), userId, body);
    }
}
