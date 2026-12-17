package zone.ancap.mechamises.answering.application;

import java.util.Objects;
import zone.ancap.mechamises.answering.domain.Triage;

/**
 * The operator's settings for answering.
 *
 * @param triage the rules for the first look; its maximum length is also the most the bot reads of any post
 * @param openingLength how many characters are enough to judge whether a suspicious mention is serious
 * @param maxReplyLength how many characters a reply may have
 */
public record AnsweringSettings(Triage triage, int openingLength, int maxReplyLength) {

    public AnsweringSettings {
        Objects.requireNonNull(triage, "triage");
    }

    /** Port: provides the settings in force right now, because the operator can change them at any time. */
    public interface Provider {

        AnsweringSettings current();
    }
}
