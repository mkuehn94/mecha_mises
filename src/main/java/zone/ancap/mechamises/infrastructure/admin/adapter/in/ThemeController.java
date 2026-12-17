package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import zone.ancap.mechamises.application.admin.port.in.Themes;
import zone.ancap.mechamises.application.admin.port.in.Themes.Theme;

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
    Selection current(Principal user) {
        return new Selection(themes.current(user.getName()));
    }

    @PutMapping("/api/v1/theme")
    @ResponseBody
    Selection save(Principal user, @RequestBody Theme theme) {
        themes.save(user.getName(), theme);
        return new Selection(theme);
    }
}
