package zone.ancap.mechamises.domain.admin;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;

public record AlertRules(int warning, int backlog, int staleMinutes, Set<Route> routes) {
    public enum Route {
        OUTAGE,
        BUDGET,
        QUEUE,
        CASES
    }

    public AlertRules {
        routes = Set.copyOf(routes);
        within(warning, 1, 100);
        within(backlog, 1, 100000);
        within(staleMinutes, 1, 10080);
    }

    private static void within(int value, int min, int max) {
        if (value < min || value > max) throw new IllegalArgumentException();
    }

    public Optional<String> budget(String limit, BigDecimal used, BigDecimal allowed) {
        if (used.compareTo(allowed) >= 0) return Optional.of(limit + "_FULL");
        var threshold = allowed.multiply(BigDecimal.valueOf(warning, 2));
        if (used.compareTo(threshold) >= 0) return Optional.of(limit + "_WARN");
        return Optional.empty();
    }

    public boolean missingPoll(long elapsedMs, int pollingSeconds) {
        return elapsedMs > Math.max(60_000L * staleMinutes, 2_000L * pollingSeconds);
    }

    public boolean send(String code) {
        return routes.contains(route(code));
    }

    private static Route route(String code) {
        if (code.contains("_BUDGET_")) return Route.BUDGET;
        return switch (code) {
            case "cases" -> Route.CASES;
            case "retry", "uncertain", "backlog" -> Route.QUEUE;
            default -> Route.OUTAGE;
        };
    }
}
