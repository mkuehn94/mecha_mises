package zone.ancap.mechamises.answering.domain;

import java.util.Objects;
import java.util.UUID;

/** Identifies one draft. */
public record DraftId(UUID value) {

    public DraftId {
        Objects.requireNonNull(value, "value");
    }
}
