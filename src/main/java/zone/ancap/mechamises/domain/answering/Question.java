package zone.ancap.mechamises.domain.answering;

import java.util.Objects;
import java.util.Optional;

/** What the bot reads of a mention: its text and the text of the parent post, neither longer than allowed. */
public record Question(PostText text, Optional<PostText> context, Language language) {

    public Question {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(language, "language");
    }

    /** Reads at most {@code maxLength} characters of the mention, and as many of its parent post. */
    public static Question from(Mention mention, int maxLength) {
        return new Question(
                mention.text().opening(maxLength),
                mention.parent().map(parent -> parent.text().opening(maxLength)),
                mention.language());
    }
}
