package in.coreeye.corevijaya.setup;

import java.util.List;
import java.util.UUID;

import in.coreeye.corevijaya.kernel.CurrentActor;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lists from Excel: check, save, take back. */
@RestController
@RequestMapping("/v1/imports")
class ImportController {

    private final ImportService imports;
    private final CurrentActor actor;

    ImportController(ImportService imports, CurrentActor actor) {
        this.imports = imports;
        this.actor = actor;
    }

    @GetMapping("/templates")
    List<ImportModels.ImportTemplate> importTemplates() {
        actor.require();
        return imports.templates();
    }

    @GetMapping
    List<ImportModels.ImportBatchView> importBatches() {
        return imports.batches(actor.require());
    }

    @PostMapping("/check")
    List<ImportModels.ImportRowResult> checkImport(@Valid @RequestBody ImportModels.CheckImport body) {
        return imports.check(actor.require(), body);
    }

    @PostMapping
    ImportModels.ImportDone runImport(@Valid @RequestBody ImportModels.RunImport body) {
        return imports.run(actor.require(), body);
    }

    @PostMapping("/{batchId}/undo")
    ImportModels.ImportUndone undoImport(@PathVariable UUID batchId) {
        return imports.undo(actor.require(), batchId);
    }
}
