package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.Principal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.admin.port.in.Activity;
import zone.ancap.mechamises.application.admin.port.in.Alerts;
import zone.ancap.mechamises.application.admin.port.in.OverviewSettings;
import zone.ancap.mechamises.application.admin.port.in.Statistics;
import zone.ancap.mechamises.application.answering.port.in.Gauge;
import zone.ancap.mechamises.application.answering.port.in.LimitReport;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.infrastructure.admin.config.SecondFactor;
import zone.ancap.mechamises.infrastructure.answering.adapter.in.MentionPolling;
import zone.ancap.mechamises.infrastructure.xaccount.config.XProperties;

/** Serves the login page and the overview. */
@Controller
class PageController {
    private final OverviewSettings preferences;
    private final SecondFactor factor;
    private final MentionPolling polling;

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    /** A line of a table, as the template needs it. The reset time is null if the number does not start again. */
    public record Row(String name, String value, String resetsAt) {}

    private final zone.ancap.mechamises.application.answering.port.in.Operations operations;
    private final Connections connections;
    private final XProperties xProperties;
    private final LimitReport limits;
    private final Expenses expenses;
    private final Activity activity;
    private final Alerts alerts;
    private final Statistics statistics;

    PageController(
            SecondFactor factor,
            MentionPolling polling,
            OverviewSettings preferences,
            zone.ancap.mechamises.application.answering.port.in.Operations operations,
            Connections connections,
            XProperties xProperties,
            LimitReport limits,
            Expenses expenses,
            Activity activity,
            Alerts alerts,
            Statistics statistics) {
        this.preferences = preferences;
        this.factor = factor;
        this.polling = polling;
        this.alerts = alerts;
        this.operations = operations;
        this.connections = connections;
        this.xProperties = xProperties;
        this.limits = limits;
        this.expenses = expenses;
        this.activity = activity;
        this.statistics = statistics;
    }

    @GetMapping("/login")
    String login(@RequestParam Map<String, String> parameters, Model model) {
        model.addAttribute("secondFactor", factor.required());
        model.addAttribute("failed", parameters.containsKey("error"));
        model.addAttribute("tooSoon", parameters.containsKey("wait"));
        model.addAttribute("loggedOut", parameters.containsKey("logout"));
        return "login";
    }

    public record Overview(
            Activity.Snapshot activity,
            List<Activity.Entry> working,
            List<Gauge> limits,
            List<Row> costs,
            List<Alerts.Incident> alerts,
            MentionPolling.Schedule schedule,
            long now) {}

    @GetMapping("/api/v1/overview")
    @ResponseBody
    Overview overview() {
        int size = preferences.current().pageSize();
        return new Overview(
                activity.snapshot(),
                activity.entries(new Activity.Filter("working", null, null, null, null, 0), size).stream()
                        .limit(size)
                        .toList(),
                limits.gauges(),
                costsToday(),
                alerts.active(),
                polling.schedule(),
                Instant.now().toEpochMilli());
    }

    @GetMapping("/api/v1/stats")
    @ResponseBody
    Dashboard stats(@ModelAttribute("period") Dashboard.Filter filter) {
        return Dashboard.load(statistics, filter, Instant.now().toEpochMilli());
    }

    @GetMapping("/stats/{name}")
    String detail(@PathVariable String name, @ModelAttribute("period") Dashboard.Filter filter, Model model) {
        Dashboard dashboard = stats(filter);
        if (!dashboard.charts().containsKey(name)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        model.addAttribute("dashboard", dashboard);
        model.addAttribute("name", name);
        return "stat";
    }

    @GetMapping("/")
    String home(Principal principal, Model model, @ModelAttribute("period") Dashboard.Filter filter) {
        model.addAttribute("dashboard", stats(filter));
        Overview overview = overview();
        model.addAttribute("snapshot", overview.activity());
        model.addAttribute("schedule", overview.schedule());
        model.addAttribute("working", overview.working());
        model.addAttribute("now", overview.now());
        model.addAttribute("incidents", overview.alerts());
        model.addAttribute("policy", operations.current());
        model.addAttribute("username", principal.getName());
        model.addAttribute(
                "limits", overview.limits().stream().map(PageController::toRow).toList());
        model.addAttribute("costs", overview.costs());
        model.addAttribute("xConfigured", xProperties.isComplete());
        connections.account().ifPresent(account -> model.addAttribute("xUsername", account.username()));
        return "home";
    }

    private List<Row> costsToday() {
        Instant today = Instant.now().truncatedTo(ChronoUnit.DAYS);
        return expenses.spentByCategorySince(today).entrySet().stream()
                .map(cost -> new Row(cost.getKey().name(), "$" + readable(cost.getValue()), null))
                .toList();
    }

    private static Row toRow(Gauge gauge) {
        String unit = gauge.limit().endsWith("BUDGET") ? "$" : "";
        return new Row(
                gauge.limit(),
                unit + readable(gauge.used()) + " / " + unit + readable(gauge.allowed()),
                gauge.resetsAt().map(TIME::format).orElse(null));
    }

    /** Shows small amounts down to a hundredth of a cent, rounded up so that nothing looks free that is not. */
    private static String readable(BigDecimal number) {
        return number.setScale(4, RoundingMode.UP).stripTrailingZeros().toPlainString();
    }
}
