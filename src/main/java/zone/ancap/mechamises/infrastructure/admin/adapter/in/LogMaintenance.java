package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.admin.port.in.OverviewSettings;

@Component
record LogMaintenance(OverviewSettings settings) {
    @Scheduled(initialDelay = 60000, fixedDelay = 3600000)
    void run() {
        settings.prune(Instant.now());
    }
}
