package zone.ancap.mechamises.answering.domain;

import java.util.regex.Pattern;

/**
 * The text of a reply as it will appear on X. It never contains a link, because X charges far more for such a post.
 *
 * <p>Length is counted in characters as a reader sees them. X counts a few characters, such as emoji, twice; that
 * refinement waits until the limit of the bot's account is confirmed.
 */
public record ReplyText(String value) {

    /** X also turns a bare domain into a link. Only common endings count, so "Geld.Der" stays ordinary text. */
    private static final Pattern LINK = Pattern.compile(
            "https?://|\\bwww\\.|\\b[\\p{L}\\p{N}-]+\\.(com|org|net|info|edu|gov|io|ai|eu|de|ch|uk)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);

    public ReplyText {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("A reply needs text");
        }
        if (LINK.matcher(value).find()) {
            throw new ReplyContainsLinkException();
        }
        value = value.strip();
    }

    /** Accepts new text only if it has at most {@code maxLength} characters. */
    public static ReplyText fitting(String value, int maxLength) {
        ReplyText text = new ReplyText(value);
        if (text.length() > maxLength) {
            throw new ReplyTooLongException(text.length(), maxLength);
        }
        return text;
    }

    public int length() {
        return value.codePointCount(0, value.length());
    }
}
