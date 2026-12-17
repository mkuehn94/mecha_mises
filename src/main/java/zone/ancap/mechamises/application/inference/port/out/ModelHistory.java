package zone.ancap.mechamises.application.inference.port.out;

import java.time.Instant;
import zone.ancap.mechamises.domain.inference.ModelAssignments;

public interface ModelHistory {
    record Version(long version, ModelAssignments models) {}

    Version latest();

    void save(long previous, ModelAssignments models, String by, Instant at);
}
