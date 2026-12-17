package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import zone.ancap.mechamises.application.admin.port.in.Alerts;
import zone.ancap.mechamises.application.admin.port.out.AlertDelivery;
import zone.ancap.mechamises.domain.admin.AlertRules;
import zone.ancap.mechamises.domain.admin.AlertRules.Route;

@Controller
class AlertsController {
    private static final String API = "/api/v1/operations/alerts";
    private final Alerts alerts;
    private final AlertDelivery delivery;

    public record Status(Alerts.Settings settings, List<Alerts.Incident> active, List<Alerts.Incident> history) {}

    public record Change(
            long revision, String chat, String token, int warning, int backlog, int staleMinutes, Set<Route> routes) {
        @Override
        public String toString() {
            return "Change[redacted]";
        }
    }

    AlertsController(Alerts alerts, AlertDelivery delivery) {
        this.alerts = alerts;
        this.delivery = delivery;
    }

    @GetMapping("/alerts")
    String page(Model model) {
        model.addAttribute("report", status());
        return "alerts";
    }

    @GetMapping(API)
    @ResponseBody
    Status status() {
        return new Status(alerts.current(), alerts.active(), alerts.history());
    }

    @PostMapping("/alerts")
    String update(@ModelAttribute("change") Change change, Principal actor, RedirectAttributes flash) {
        try {
            save(change, actor);
            flash.addFlashAttribute("result", "saved");
        } catch (ResponseStatusException failure) {
            flash.addFlashAttribute("result", "invalid");
        }
        return "redirect:/alerts";
    }

    @PutMapping(API)
    @ResponseBody
    Alerts.Settings save(@RequestBody Change change, Principal actor) {
        try {
            var rules = new AlertRules(
                    change.warning(),
                    change.backlog(),
                    change.staleMinutes(),
                    change.routes() == null ? Set.of() : change.routes());
            alerts.change(
                    change.revision(),
                    Objects.requireNonNullElse(change.chat(), ""),
                    change.token(),
                    rules,
                    actor.getName());
            return alerts.current();
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        } catch (ConcurrentModificationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    @PostMapping("/alerts/{id}/ack")
    String read(@PathVariable long id) {
        alerts.acknowledge(id);
        return "redirect:/alerts";
    }

    @PostMapping(API + "/{id}/ack")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void acknowledge(@PathVariable long id) {
        alerts.acknowledge(id);
    }

    @PostMapping("/alerts/test")
    String test(RedirectAttributes flash) {
        flash.addFlashAttribute("result", send() ? "sent" : "failed");
        return "redirect:/alerts";
    }

    @PostMapping(API + "/test")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void testDelivery() {
        if (!send()) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
    }

    private boolean send() {
        return delivery.send(alerts.current().revision(), "Mecha Mises · Telegram test");
    }
}
