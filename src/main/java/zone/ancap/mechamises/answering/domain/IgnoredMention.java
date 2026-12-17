package zone.ancap.mechamises.answering.domain;

import java.time.Instant;
import java.util.Objects;

/** A mention that gets no answer. The detail says what led to the reason, so that it can be understood later. */
public record IgnoredMention(PostId mention, AuthorId author, IgnoreReason reason, String detail, Instant at) {

    public IgnoredMention {
        Objects.requireNonNull(mention, "mention");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(detail, "detail");
        Objects.requireNonNull(at, "at");
    }
}
