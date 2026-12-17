package zone.ancap.mechamises.answering.domain;

import java.util.Arrays;
import java.util.Objects;
import java.util.regex.Pattern;

/** The text of a post somebody else wrote on X. It can be empty, for example when the post is only a picture. */
public record PostText(String value) {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern HANDLE_OR_LINK = Pattern.compile("@.*|https?://.*");
    private static final Pattern LETTER_OR_DIGIT = Pattern.compile("[\\p{L}\\p{N}]");

    public PostText {
        Objects.requireNonNull(value, "value");
    }

    public int length() {
        return value.codePointCount(0, value.length());
    }

    /** Counts the words, leaving out handles, links, and anything without a letter or digit. */
    public int wordCount() {
        return (int) Arrays.stream(WHITESPACE.split(value))
                .filter(part -> !HANDLE_OR_LINK.matcher(part).matches())
                .filter(part -> LETTER_OR_DIGIT.matcher(part).find())
                .count();
    }

    /** Returns the first {@code maxLength} characters, or the whole text if it is not longer than that. */
    public PostText opening(int maxLength) {
        if (length() <= maxLength) {
            return this;
        }
        return new PostText(value.substring(0, value.offsetByCodePoints(0, maxLength)));
    }
}
