package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.security.Principal;
import java.util.ConcurrentModificationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import zone.ancap.mechamises.application.admin.port.in.OverviewSettings;
import zone.ancap.mechamises.domain.admin.OverviewPolicy;

@Controller
record OverviewController(OverviewSettings settings) {
    @GetMapping("/api/v1/settings/overview")
    @ResponseBody
    OverviewPolicy current() {
        return settings.current();
    }

    @PutMapping("/api/v1/settings/overview")
    @ResponseBody
    OverviewPolicy save(@RequestBody OverviewPolicy policy, Principal user) {
        return settings.save(policy, user.getName());
    }

    @PostMapping("/settings/overview")
    String update(@ModelAttribute OverviewPolicy policy, Principal user) {
        try {
            save(policy, user);
            return "redirect:/?overview=saved";
        } catch (ConcurrentModificationException outdated) {
            return "redirect:/?overview=stale";
        }
    }

    @ExceptionHandler(ConcurrentModificationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    void conflict() {}
}
