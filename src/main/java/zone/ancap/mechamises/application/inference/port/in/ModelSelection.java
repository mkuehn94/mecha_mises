package zone.ancap.mechamises.application.inference.port.in;

import java.time.Instant;
import java.util.List;
import zone.ancap.mechamises.application.inference.port.out.ModelHistory.Version;
import zone.ancap.mechamises.domain.inference.ModelAssignments;

public interface ModelSelection {
    record Options(Version current, List<String> ids, Instant fetchedAt, boolean stale) {}

    Options refresh();

    void forgetCatalog();

    Version current();

    void assign(long version, ModelAssignments choices, String operator);
}
