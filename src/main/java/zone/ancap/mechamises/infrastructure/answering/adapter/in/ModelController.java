package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.util.ConcurrentModificationException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.inference.port.in.ModelPreferences;
import zone.ancap.mechamises.application.inference.port.in.ModelSelection;
import zone.ancap.mechamises.application.inference.port.out.ModelHistory.Version;
import zone.ancap.mechamises.domain.inference.ModelAssignments;
import zone.ancap.mechamises.domain.inference.ModelInstructions;

@Controller
public class ModelController {
    private final ModelSelection selection;

    private final ModelPreferences preferences;

    public ModelController(ModelSelection selection, ModelPreferences preferences) {
        this.preferences = preferences;
        this.selection = selection;
    }

    @GetMapping("/models")
    String page(Model page) {
        page.addAttribute("options", selection.refresh());
        page.addAttribute("instructions", preferences.current());
        return "models";
    }

    @PostMapping("/models")
    String update(@RequestParam long version, @ModelAttribute ModelAssignments choices, Principal operator) {
        try {
            selection.assign(version, choices, operator.getName());
            return "redirect:/models?saved";
        } catch (ConcurrentModificationException | IllegalArgumentException e) {
            return "redirect:/models?invalid";
        }
    }

    @GetMapping("/api/v1/models")
    @ResponseBody
    ModelSelection.Options options() {
        return selection.refresh();
    }

    @PostMapping("/api/v1/models")
    @ResponseBody
    Version assign(@RequestBody Version change, Principal operator) {
        if (change.models() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        try {
            selection.assign(change.version(), change.models(), operator.getName());
            return selection.current();
        } catch (ConcurrentModificationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    @GetMapping("/api/v1/models/instructions")
    @ResponseBody
    ModelInstructions instructions() {
        return preferences.current();
    }

    @PostMapping("/api/v1/models/instructions")
    @ResponseBody
    ModelInstructions save(@RequestBody ModelInstructions request, Principal operator) {
        try {
            return preferences.save(request, operator.getName());
        } catch (ConcurrentModificationException outdated) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    @PostMapping("/models/instructions")
    String updateInstructions(
            @RequestParam long version,
            @RequestParam String classification,
            @RequestParam String searchTerms,
            @RequestParam String blockedProviders,
            Principal operator) {
        try {
            List<String> providers = blockedProviders.isBlank() ? List.of() : List.of(blockedProviders.split(",", -1));
            preferences.save(
                    new ModelInstructions(version, classification, searchTerms, providers), operator.getName());
            return "redirect:/models?saved";
        } catch (IllegalArgumentException | ConcurrentModificationException invalid) {
            return "redirect:/models?invalid";
        }
    }
}
