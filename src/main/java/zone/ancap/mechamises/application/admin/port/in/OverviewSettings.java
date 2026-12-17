package zone.ancap.mechamises.application.admin.port.in;

import zone.ancap.mechamises.domain.admin.OverviewPolicy;

public interface OverviewSettings {
    OverviewPolicy current();

    void prune(java.time.Instant now);

    OverviewPolicy save(OverviewPolicy settings, String actor);
}
