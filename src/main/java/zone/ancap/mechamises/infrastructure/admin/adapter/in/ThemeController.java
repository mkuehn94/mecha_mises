package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.admin.port.in.Themes;
import zone.ancap.mechamises.application.admin.port.in.Themes.Theme;
import zone.ancap.mechamises.domain.admin.ApiKey;

@Controller
class ThemeController {
    public record Selection(Theme theme) {}

    private final Themes themes;

    ThemeController(Themes themes) {
        this.themes = themes;
    }

    @PostMapping("/theme")
    String update(Principal user, @RequestParam Theme theme) {
        themes.save(user.getName(), theme);
        return "redirect:/";
    }

    @GetMapping("/api/v1/theme")
    @ResponseBody
    Selection current(Authentication user) {
        return new Selection(themes.current(owner(user)));
    }

    @PutMapping("/api/v1/theme")
    @ResponseBody
    Selection save(Authentication user, @RequestBody Selection selection) {
        if (selection.theme() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        themes.save(owner(user), selection.theme());
        return selection;
    }

    private static String owner(Authentication user) {
        return user.getDetails() instanceof ApiKey key ? key.owner() : user.getName();
    }
}
