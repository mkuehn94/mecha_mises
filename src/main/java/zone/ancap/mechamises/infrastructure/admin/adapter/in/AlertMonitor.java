package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.admin.port.in.Activity;
import zone.ancap.mechamises.application.admin.port.in.Alerts;
import zone.ancap.mechamises.application.admin.port.out.AlertDelivery;
import zone.ancap.mechamises.application.admin.service.DetectAlerts;
import zone.ancap.mechamises.application.answering.port.in.LimitReport;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.xaccount.service.AccountSession;

@Component
@EnableScheduling
class AlertMonitor {
    private final Alerts alerts;
    private final Activity activity;
    private final LimitReport limits;
    private final Operations operations;
    private final AlertDelivery delivery;
    private final MessageSource messages;
    private final long startup = System.currentTimeMillis();

    AlertMonitor(
            Alerts alerts,
            Activity activity,
            LimitReport limits,
            Operations operations,
            AlertDelivery delivery,
            MessageSource messages) {
        this.alerts = alerts;
        this.activity = activity;
        this.limits = limits;
        this.operations = operations;
        this.delivery = delivery;
        this.messages = messages;
    }

    @Scheduled(initialDelay = 15000, fixedDelay = 30000)
    void tick() {
        List<Alerts.Incident> batch;
        Alerts.Settings settings = alerts.current();
        try (var ignored = AccountSession.use()) {
            var detector = new DetectAlerts(settings.rules());
            var conditions = detector.detect(
                    activity.snapshot(),
                    limits.gauges(),
                    operations.current(),
                    System.currentTimeMillis(),
                    startup,
                    alerts.outages());
            alerts.reconcile(conditions);
            batch = alerts.active();
        }
        for (var incident : batch) {
            if (incident.delivered() != null || !settings.rules().send(incident.code())) continue;
            String name = messages.getMessage("alert." + incident.code(), null, incident.code(), Locale.GERMAN);
            if (!delivery.send(settings.revision(), "Mecha Mises · " + name + " " + incident.detail())) break;
            alerts.delivered(incident.id());
        }
    }
}
