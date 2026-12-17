package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.admin.port.in.Activity;
import zone.ancap.mechamises.application.admin.port.in.Activity.*;
import zone.ancap.mechamises.application.admin.port.in.OverviewSettings;

@Controller
class QueuesController {
    private final OverviewSettings preferences;
    private final Activity activity;

    QueuesController(OverviewSettings preferences, Activity activity) {
        this.preferences = preferences;
        this.activity = activity;
    }

    public record Page(List<Entry> entries, boolean more) {}

    public record Timeline(Entry mention, List<Step> steps) {}

    @GetMapping("/queues")
    String queues(@ModelAttribute Filter filter, Model model) {
        model.addAttribute("snapshot", activity.snapshot());
        model.addAttribute("page", page(filter));
        model.addAttribute("now", Instant.now().toEpochMilli());
        return "queues";
    }

    @GetMapping("/api/v1/queues")
    @ResponseBody
    Page page(@ModelAttribute Filter filter) {
        if (filter.page() != null && filter.page() < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        int size = preferences.current().pageSize();
        var rows = activity.entries(filter, size);
        return new Page(rows.stream().limit(size).toList(), rows.size() > size);
    }

    @GetMapping("/queues/{id}")
    String timeline(@PathVariable String id, Model model) {
        model.addAttribute("timeline", details(id));
        model.addAttribute("now", Instant.now().toEpochMilli());
        return "timeline";
    }

    @GetMapping("/api/v1/queues/{id}")
    @ResponseBody
    Timeline details(@PathVariable String id) {
        Entry entry = activity.mention(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new Timeline(entry, activity.steps(id));
    }
}
