package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.domain.answering.*;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ManualGeneration;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ManualGeneration.Failure;

@Controller
public record GenerationController(ManualGeneration generation) {
    record Regenerate(Integer version) {}

    record Reprocess(String account, Integer attempts) {}

    @GetMapping("/api/v1/failed")
    @ResponseBody
    List<Failure> failures(@RequestParam(defaultValue = "1") int page) {
        return generation.failures(page);
    }

    @GetMapping("/failed")
    String failed(@RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("failures", failures(page));
        model.addAttribute("page", Math.max(1, page));
        return "failed";
    }

    @PostMapping("/api/v1/drafts/{id}/regenerate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void regenerate(@PathVariable UUID id, @RequestBody Regenerate command, Principal actor) {
        if (command.version() == null) throw new IllegalArgumentException();
        generation.regenerate(new DraftId(id), command.version(), new Operator(actor.getName()));
    }

    @PostMapping("/api/v1/mentions/{id}/reprocess")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reprocess(@PathVariable String id, @RequestBody Reprocess command, Principal actor) {
        if (command.account() == null || command.attempts() == null) throw new IllegalArgumentException();
        generation.reprocess(new PostId(id), command.account(), command.attempts(), new Operator(actor.getName()));
    }

    @PostMapping("/drafts/{id}/regenerate")
    String revise(@PathVariable UUID id, Regenerate command, Principal actor, RedirectAttributes redirect) {
        return run(() -> regenerate(id, command, actor), redirect, "/drafts");
    }

    @PostMapping("/mentions/{id}/reprocess")
    String retry(@PathVariable String id, Reprocess command, Principal actor, RedirectAttributes redirect) {
        return run(() -> reprocess(id, command, actor), redirect, "/failed");
    }

    private String run(Runnable task, RedirectAttributes redirect, String from) {
        try {
            task.run();
            redirect.addFlashAttribute("generated", true);
            return "redirect:/drafts";
        } catch (ConcurrentModificationException | ServiceUnavailableException e) {
            redirect.addFlashAttribute("blocked", Objects.toString(e.getMessage(), "CONFLICT"));
            return "redirect:" + from;
        }
    }

    @ExceptionHandler(ConcurrentModificationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    void blocked() {}

    @ExceptionHandler(ServiceUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    void unavailable() {}

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    void missing() {}

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    void invalid() {}
}
