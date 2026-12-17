package zone.ancap.mechamises.answering.domain;

import java.util.Objects;
import java.util.Optional;

/**
 * A post that tags the bot, together with the post it replies to, if there is one.
 *
 * @param addressesBot whether the author typed the tag; in replies, X also adds tags by itself
 */
public record Mention(
        PostId id,
        AuthorId author,
        PostText text,
        Language language,
        Optional<ParentPost> parent,
        boolean addressesBot) {

    public Mention {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(language, "language");
        Objects.requireNonNull(parent, "parent");
    }
}
