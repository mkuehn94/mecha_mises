package zone.ancap.mechamises.answering.domain;

import java.time.Instant;
import java.util.Objects;

/** An operator's decision on a draft: who decided, and when. */
public record Review(Operator by, Instant at) {

    public Review {
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(at, "at");
    }
}
