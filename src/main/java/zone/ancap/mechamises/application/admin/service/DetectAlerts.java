package zone.ancap.mechamises.application.admin.service;

import java.util.*;
import zone.ancap.mechamises.application.admin.port.in.Activity.*;
import zone.ancap.mechamises.application.answering.port.in.Gauge;
import zone.ancap.mechamises.domain.admin.AlertRules;
import zone.ancap.mechamises.domain.answering.RunPolicy;

public final class DetectAlerts {
    private final AlertRules rules;

    public DetectAlerts(AlertRules rules) {
        this.rules = rules;
    }

    public Map<String, String> detect(
            Snapshot snapshot, List<Gauge> limits, RunPolicy mode, long now, long since, Set<String> failures) {
        Map<String, String> alerts = new LinkedHashMap<>();
        for (Gauge gauge : limits) {
            if (gauge.limit().endsWith("_BUDGET"))
                rules.budget(gauge.limit(), gauge.used(), gauge.allowed())
                        .ifPresent(code -> alerts.put(
                                code,
                                gauge.used().toPlainString() + " / "
                                        + gauge.allowed().toPlainString() + " USD"));
        }
        queues(snapshot.queues(), alerts);
        if (mode.polling() && !mode.stopped() && !mode.account().isBlank()) {
            for (String failure : failures) alerts.put(failure, "");
            poll(snapshot.polls(), mode, now, since, alerts);
        }
        return alerts;
    }

    private void queues(List<Count> counts, Map<String, String> alerts) {
        long backlog = 0;
        for (var count : counts) {
            switch (count.queue()) {
                case "inbox", "review" -> backlog += count.total();
                case "cases", "retry", "uncertain" -> alerts.put(count.queue(), String.valueOf(count.total()));
                default -> {}
            }
        }
        if (backlog >= rules.backlog()) alerts.put("backlog", String.valueOf(backlog));
    }

    private void poll(List<Poll> polls, RunPolicy mode, long now, long since, Map<String, String> alerts) {
        long last = since;
        if (!polls.isEmpty()) {
            Poll run = polls.getFirst();
            last = run.finished() == null ? run.started() : run.finished();
            if (run.error() != null) alerts.put("pollError", "#" + run.id());
        }
        if (!alerts.containsKey("X_BUDGET_FULL") && rules.missingPoll(now - last, mode.intervalSeconds()))
            alerts.put("stale", "");
    }
}
