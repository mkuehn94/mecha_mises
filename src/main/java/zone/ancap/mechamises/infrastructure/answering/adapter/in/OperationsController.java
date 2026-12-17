package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.util.ConcurrentModificationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.domain.answering.RunPolicy;

@Controller
public record OperationsController(Operations controls) {
    @GetMapping("/operations")
    String page(Model model) {
        model.addAttribute("policy", controls.current());
        return "operations";
    }

    @GetMapping("/api/v1/operations")
    @ResponseBody
    RunPolicy current() {
        return controls.current();
    }

    @PostMapping("/operations")
    String change(@ModelAttribute RunPolicy policy, Principal actor) {
        controls.change(policy, actor.getName());
        return "redirect:/operations";
    }

    @PostMapping("/api/v1/operations")
    @ResponseBody
    RunPolicy update(@RequestBody RunPolicy policy, Principal actor) {
        controls.change(policy, actor.getName());
        return current();
    }

    @PostMapping("/operations/stop")
    String stop(Principal actor) {
        controls.stop(actor.getName());
        return "redirect:/";
    }

    @PostMapping("/api/v1/operations/stop")
    @ResponseBody
    RunPolicy halt(Principal actor) {
        controls.stop(actor.getName());
        return current();
    }

    @ExceptionHandler(ConcurrentModificationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    @ResponseBody
    String conflict() {
        return "Reload settings before saving.";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ResponseBody
    String invalid() {
        return "Invalid operating settings.";
    }
}
