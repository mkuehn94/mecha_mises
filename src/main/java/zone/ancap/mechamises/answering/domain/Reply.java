package zone.ancap.mechamises.answering.domain;

import java.time.Instant;
import java.util.Objects;

/** A draft that was posted on X: the post it became, and when. */
public record Reply(PostId id, Instant postedAt) {

    public Reply {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(postedAt, "postedAt");
    }
}
