package in.coreeye.corevijaya.patient;

import java.util.List;
import java.util.UUID;

import in.coreeye.corevijaya.kernel.CurrentActor;
import in.coreeye.corevijaya.patient.PatientModels.PatientView;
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

@RestController
@RequestMapping("/v1/patients")
class PatientController {

    private final PatientService patients;
    private final CurrentActor actor;

    PatientController(PatientService patients, CurrentActor actor) {
        this.patients = patients;
        this.actor = actor;
    }

    @GetMapping
    List<PatientView> searchPatients(@RequestParam(required = false) String q, @RequestParam(required = false) Integer limit) {
        return patients.search(actor.require(), q, limit);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PatientView registerPatient(@Valid @RequestBody PatientModels.RegisterPatient body) {
        return patients.register(actor.require(), body);
    }

    @GetMapping("/{patientId}")
    PatientView patient(@PathVariable UUID patientId) {
        return patients.view(actor.require(), patientId);
    }

    /** Other records that look like the same person. */
    @GetMapping("/{patientId}/duplicates")
    List<PatientView> possibleDuplicates(@PathVariable UUID patientId) {
        return patients.duplicatesOf(actor.require(), patientId);
    }

    @PostMapping("/{patientId}/merge")
    PatientView mergePatient(@PathVariable UUID patientId, @Valid @RequestBody PatientModels.MergePatient body) {
        return patients.merge(actor.require(), patientId, body);
    }

    @GetMapping("/{patientId}/consents")
    List<PatientModels.ConsentView> consents(@PathVariable UUID patientId) {
        return patients.consents(actor.require(), patientId);
    }

    @PostMapping("/{patientId}/consents")
    List<PatientModels.ConsentView> recordConsent(@PathVariable UUID patientId, @Valid @RequestBody PatientModels.RecordConsent body) {
        return patients.recordConsent(actor.require(), patientId, body);
    }

    @GetMapping("/{patientId}/allergies")
    List<PatientModels.AllergyView> patientAllergies(@PathVariable UUID patientId) {
        return patients.allergies(actor.require(), patientId);
    }

    @PostMapping("/{patientId}/allergies")
    List<PatientModels.AllergyView> noteAllergy(@PathVariable UUID patientId, @Valid @RequestBody PatientModels.NoteAllergy body) {
        return patients.noteAllergy(actor.require(), patientId, body);
    }

    @PostMapping("/{patientId}/allergies/{allergyId}/end")
    List<PatientModels.AllergyView> endAllergy(@PathVariable UUID patientId, @PathVariable UUID allergyId, @Valid @RequestBody PatientModels.EndAllergy body) {
        return patients.endAllergy(actor.require(), patientId, allergyId, body);
    }

    @PutMapping("/{patientId}")
    PatientView updatePatient(@PathVariable UUID patientId, @Valid @RequestBody PatientModels.UpdatePatient body) {
        return patients.update(actor.require(), patientId, body);
    }
}
