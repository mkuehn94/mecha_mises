package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.util.ConcurrentModificationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.inference.port.in.ModelSelection;
import zone.ancap.mechamises.application.inference.port.out.ModelHistory.Version;
import zone.ancap.mechamises.domain.inference.ModelAssignments;

@Controller
public class ModelController {
    private final ModelSelection selection;

    public ModelController(ModelSelection selection) {
        this.selection = selection;
    }

    @GetMapping("/models")
    String page(Model page) {
        page.addAttribute("options", selection.refresh());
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
}
