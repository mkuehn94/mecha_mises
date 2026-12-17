package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public record AuditController(ActionLog log) {
    @GetMapping("/audit")
    String history(@RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("actions", log.recent(page));
        model.addAttribute("page", Math.max(1, page));
        return "audit";
    }

    @GetMapping("/api/v1/audit")
    @ResponseBody
    List<ActionLog.Action> actions(@RequestParam(defaultValue = "1") int page) {
        return log.recent(page);
    }
}
