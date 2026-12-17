package zone.ancap.mechamises.answering.domain;

/**
 * The text of a reply as it will appear on X.
 *
 * <p>Length is counted in characters as a reader sees them. X counts a few characters, such as emoji, twice; that
 * refinement waits until the limit of the bot's account is confirmed.
 */
public record ReplyText(String value) {

    public ReplyText {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("A reply needs text");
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
