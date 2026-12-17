package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import zone.ancap.mechamises.application.answering.port.out.ReplyChecks;
import zone.ancap.mechamises.application.answering.service.*;
import zone.ancap.mechamises.domain.answering.CheckPolicy;

@Controller
public record ReconciliationController(ReplyChecks checks, ReconcileReplies reconcile, ReviewDrafts review) {
    public record Result(ReplyChecks.Status status) {}

    @GetMapping("/api/v1/settings/reconciliation")
    @ResponseBody
    CheckPolicy settings() {
        return checks.current();
    }

    @GetMapping("/api/v1/drafts/checks")
    @ResponseBody
    List<ReplyChecks.State> pending() {
        return checks.pending();
    }

    @PostMapping("/api/v1/settings/reconciliation")
    @ResponseBody
    CheckPolicy update(@RequestBody CheckPolicy policy, Principal actor) {
        checks.save(policy, actor.getName());
        return settings();
    }

    @PostMapping("/drafts/checks")
    String save(@ModelAttribute CheckPolicy policy, Principal actor) {
        try {
            update(policy, actor);
            return "redirect:/drafts?configured";
        } catch (ConcurrentModificationException outdated) {
            return "redirect:/drafts?checked=STALE";
        }
    }

    @PostMapping("/api/v1/drafts/{id}/check")
    @ResponseBody
    Result lookup(@PathVariable UUID id) {
        synchronized (review) {
            return new Result(reconcile.manual(id));
        }
    }

    @PostMapping("/drafts/{id}/check")
    String check(@PathVariable UUID id) {
        try {
            return "redirect:/drafts?checked=" + lookup(id).status();
        } catch (ConcurrentModificationException outdated) {
            return "redirect:/drafts?checked=STALE";
        }
    }

    @ExceptionHandler(ConcurrentModificationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    void changed() {}
}
