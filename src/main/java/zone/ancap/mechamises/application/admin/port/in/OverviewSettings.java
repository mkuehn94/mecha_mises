package zone.ancap.mechamises.application.admin.port.in;

import zone.ancap.mechamises.domain.admin.OverviewPolicy;

public interface OverviewSettings {
    OverviewPolicy current();

    OverviewPolicy save(OverviewPolicy settings, String actor);
}
