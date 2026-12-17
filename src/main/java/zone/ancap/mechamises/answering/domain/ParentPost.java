package zone.ancap.mechamises.answering.domain;

import java.util.Objects;

/**
 * The post a mention replies to, read only as context for the question.
 *
 * <p>It deliberately knows nothing about its own parent: the bot looks one level up and no further.
 */
public record ParentPost(PostId id, PostText text) {

    public ParentPost {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(text, "text");
    }
}
