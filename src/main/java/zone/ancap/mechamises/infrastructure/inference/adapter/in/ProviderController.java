package zone.ancap.mechamises.infrastructure.inference.adapter.in;

import java.security.Principal;
import java.util.ConcurrentModificationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.inference.port.in.ModelSelection;
import zone.ancap.mechamises.application.inference.port.in.ProviderSettings;
import zone.ancap.mechamises.application.inference.port.in.ProviderSettings.Change;
import zone.ancap.mechamises.application.inference.port.in.ProviderSettings.View;

@Controller
public record ProviderController(ProviderSettings settings, ModelSelection models) {
    @GetMapping("/models/provider")
    String page(Model model) {
        model.addAttribute("provider", settings.current());
        return "provider";
    }

    @PostMapping("/models/provider")
    String save(
            @RequestParam long version,
            @RequestParam String baseUrl,
            @RequestParam int timeoutSeconds,
            @RequestParam(defaultValue = "") String apiKey,
            @RequestParam(defaultValue = "false") boolean clearKey,
            Principal actor) {
        try {
            update(new Change(version, baseUrl, timeoutSeconds, apiKey, clearKey), actor);
            return "redirect:/models/provider?saved";
        } catch (ResponseStatusException failure) {
            return failure.getStatusCode() == HttpStatus.CONFLICT
                    ? "redirect:/models/provider?conflict"
                    : "redirect:/models/provider?invalid";
        }
    }

    @GetMapping("/api/v1/models/provider")
    @ResponseBody
    View current() {
        return settings.current();
    }

    @PutMapping("/api/v1/models/provider")
    @ResponseBody
    View update(@RequestBody Change change, Principal actor) {
        try {
            var result = settings.save(change, actor.getName());
            models.forgetCatalog();
            return result;
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        } catch (ConcurrentModificationException conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
