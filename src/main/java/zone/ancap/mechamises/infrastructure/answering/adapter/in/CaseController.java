package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.answering.port.out.Cases;
import zone.ancap.mechamises.application.answering.service.ReviewCases;
import zone.ancap.mechamises.application.inference.port.in.ModelSelection;
import zone.ancap.mechamises.application.xaccount.service.AccountSession;
import zone.ancap.mechamises.domain.answering.*;
import zone.ancap.mechamises.domain.answering.ReviewCase.*;

@Controller
public record CaseController(Cases cases, ReviewCases review, ModelSelection models) {
    public record Entry(ReviewCase item, List<Event> history) {}

    public record Overview(List<Entry> entries, List<Policy> policies, String model, List<Event> history) {}

    @GetMapping("/api/v1/cases")
    @ResponseBody
    Overview data(@RequestParam(required = false) String mention) {
        try (var session = AccountSession.use()) {
            var entries = cases.open().stream()
                    .map(item -> new Entry(item, cases.history(item.mention())))
                    .toList();
            var policies =
                    List.of(cases.policy(IgnoreReason.NO_SOURCE_FOUND), cases.policy(IgnoreReason.NO_ACCEPTABLE_REPLY));
            return new Overview(
                    entries,
                    policies,
                    models.current().models().review(),
                    mention == null ? List.of() : cases.history(mention));
        }
    }

    @GetMapping("/cases")
    String page(Model page, @RequestParam(required = false) String mention) {
        page.addAttribute("overview", data(mention));
        return "cases";
    }

    @PostMapping("/cases")
    String act(@ModelAttribute Command command, Principal actor) {
        return submit(() -> review.act(command, actor.getName()));
    }

    public record PolicyForm(
            String account,
            IgnoreReason reason,
            int version,
            Boolean useModel,
            Boolean allowPublish,
            java.math.BigDecimal dailyLimit,
            String prompt) {
        Policy policy() {
            return new Policy(
                    account,
                    reason,
                    version,
                    Boolean.TRUE.equals(useModel),
                    Boolean.TRUE.equals(allowPublish),
                    dailyLimit,
                    prompt,
                    null);
        }
    }

    @PostMapping("/cases/policy")
    String configure(@ModelAttribute PolicyForm form, Principal actor) {
        return submit(() -> cases.configure(form.policy(), actor.getName()));
    }

    private static String submit(Runnable action) {
        try {
            action.run();
            return "redirect:/cases?saved";
        } catch (IllegalArgumentException | ConcurrentModificationException e) {
            return "redirect:/cases?failed";
        }
    }

    @PostMapping("/api/v1/cases")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void actApi(@RequestBody Command command, Principal actor) {
        if (command.action() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        review.act(command, actor.getName());
    }

    @PostMapping("/api/v1/cases/policy")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void configureApi(@RequestBody Policy policy, Principal actor) {
        cases.configure(policy, actor.getName());
    }

    @ExceptionHandler(ConcurrentModificationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    void changed() {}

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    void invalid() {}
}
