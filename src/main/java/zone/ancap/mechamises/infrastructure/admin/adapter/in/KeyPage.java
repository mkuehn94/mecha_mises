package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.security.Principal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.admin.service.ManageKeys.Actor;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;

@Controller
class KeyPage {
    private static final String BACK = "redirect:/keys";
    private final ManageKeys keys;

    KeyPage(ManageKeys keys) {
        this.keys = keys;
    }

    @GetMapping("/keys")
    String list(Model model) {
        model.addAttribute("keys", keys.list());
        model.addAttribute("permissions", Permission.values());
        model.addAttribute("now", Instant.now());
        model.addAttribute("expiry", LocalDate.now(ZoneOffset.UTC).plusDays(30).toString());
        return "keys";
    }

    @PostMapping("/keys")
    String create(
            Principal principal,
            @RequestParam String name,
            @RequestParam Set<Permission> permissions,
            @RequestParam LocalDate expiresAt,
            RedirectAttributes redirect) {
        var key = keys.create(
                Actor.operator(principal.getName()),
                name,
                permissions,
                expiresAt.atStartOfDay().toInstant(ZoneOffset.UTC));
        redirect.addFlashAttribute("issued", key.secret());
        return BACK;
    }

    @PostMapping("/keys/{id}/rotate")
    String rotate(Principal principal, @PathVariable UUID id, RedirectAttributes redirect) {
        redirect.addFlashAttribute(
                "issued", keys.rotate(Actor.operator(principal.getName()), id).secret());
        return BACK;
    }

    @PostMapping("/keys/{id}/revoke")
    String revoke(Principal principal, @PathVariable UUID id) {
        keys.revoke(Actor.operator(principal.getName()), id);
        return BACK;
    }

    @ExceptionHandler({IllegalArgumentException.class, NoSuchElementException.class})
    String invalid(RedirectAttributes redirect) {
        redirect.addFlashAttribute("invalid", true);
        return BACK;
    }
}
