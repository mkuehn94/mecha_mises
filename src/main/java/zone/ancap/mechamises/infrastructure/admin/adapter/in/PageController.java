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
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import zone.ancap.mechamises.application.answering.port.in.Gauge;
import zone.ancap.mechamises.application.answering.port.in.LimitReport;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.infrastructure.xaccount.config.XProperties;

/** Serves the login page and the overview. */
@Controller
class PageController {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    /** A line of a table, as the template needs it. The reset time is null if the number does not start again. */
    public record Row(String name, String value, String resetsAt) {}

    private final Connections connections;
    private final XProperties xProperties;
    private final LimitReport limits;
    private final Expenses expenses;

    PageController(Connections connections, XProperties xProperties, LimitReport limits, Expenses expenses) {
        this.connections = connections;
        this.xProperties = xProperties;
        this.limits = limits;
        this.expenses = expenses;
    }

    @GetMapping("/login")
    String login(@RequestParam Map<String, String> parameters, Model model) {
        model.addAttribute("failed", parameters.containsKey("error"));
        model.addAttribute("tooSoon", parameters.containsKey("wait"));
        model.addAttribute("loggedOut", parameters.containsKey("logout"));
        return "login";
    }

    @GetMapping("/")
    String home(Principal principal, Model model) {
        model.addAttribute("username", principal.getName());
        model.addAttribute(
                "limits", limits.gauges().stream().map(PageController::toRow).toList());
        model.addAttribute("costs", costsToday());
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
