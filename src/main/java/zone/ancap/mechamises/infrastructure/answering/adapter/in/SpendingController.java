package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.util.ConcurrentModificationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import zone.ancap.mechamises.application.policy.port.in.Spending;
import zone.ancap.mechamises.domain.policy.SpendingPlan;

@Controller
public record SpendingController(Spending spending) {
    @GetMapping("/settings/spending")
    String show(Model model) {
        model.addAttribute("plan", spending.current());
        return "spending";
    }

    @PostMapping("/settings/spending")
    String update(@ModelAttribute SpendingPlan plan, Principal actor) {
        spending.update(plan, actor.getName());
        return "redirect:/settings/spending";
    }

    @GetMapping("/api/v1/settings/spending")
    @ResponseBody
    SpendingPlan current() {
        return spending.current();
    }

    @PostMapping("/api/v1/settings/spending")
    @ResponseBody
    SpendingPlan change(@RequestBody SpendingPlan plan, Principal actor) {
        spending.update(plan, actor.getName());
        return current();
    }

    @ExceptionHandler(ConcurrentModificationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    @ResponseBody
    String conflict() {
        return "Reload limits before saving.";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ResponseBody
    String invalid() {
        return "Invalid limit.";
    }
}
