package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.util.Map;
import java.util.Optional;

/** The two parts of the instructions for writing replies. The operator can change both. */
public enum ReplyPrompt {
    /** Who the bot is, how it sounds and how it argues. */
    PERSONA,
    /** What the program relies on, such as the word the model writes when the sources do not answer a post. */
    RULES;

    private static final int MOST_CHARACTERS = 10_000;

    public static int mostCharacters() {
        return MOST_CHARACTERS;
    }

    /** The text as it is stored and sent, or empty if it cannot be used. Browsers send line breaks as CR LF. */
    public static Optional<String> usable(String text) {
        return Optional.of(text.replace("\r\n", "\n").strip())
                .filter(clean -> !clean.isEmpty() && clean.length() <= MOST_CHARACTERS);
    }

    public static String joined(Map<ReplyPrompt, String> texts) {
        return texts.get(PERSONA) + "\n\n" + texts.get(RULES);
    }
}
