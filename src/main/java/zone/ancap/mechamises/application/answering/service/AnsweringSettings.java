package zone.ancap.mechamises.application.answering.service;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import zone.ancap.mechamises.domain.answering.Triage;

/**
 * The operator's settings for answering.
 *
 * @param triage the rules for the first look; its maximum length is also the most the bot reads of any post
 * @param openingLength how many characters are enough to judge whether a suspicious mention is serious
 * @param maxReplyLength how many characters a reply may have
 * @param mostTries after how many failed tries the bot gives up on a mention
 * @param reviewPeriod how long a draft waits for review before it expires
 */
public record AnsweringSettings(
        Triage triage, int openingLength, int maxReplyLength, int mostTries, Duration reviewPeriod) {

    public AnsweringSettings {
        Objects.requireNonNull(triage, "triage");
        Objects.requireNonNull(reviewPeriod, "reviewPeriod");
    }

    public static AnsweringSettings from(Map<AnsweringSetting, Integer> values) {
        return new AnsweringSettings(
                new Triage(values.get(AnsweringSetting.FEWEST_WORDS), values.get(AnsweringSetting.MOST_CHARACTERS)),
                values.get(AnsweringSetting.OPENING_LENGTH),
                values.get(AnsweringSetting.MAX_REPLY_LENGTH),
                values.get(AnsweringSetting.MOST_TRIES),
                Duration.ofHours(values.get(AnsweringSetting.REVIEW_HOURS)));
    }

    /** Port: provides the settings in force right now, because the operator can change them at any time. */
    public interface Provider {

        AnsweringSettings current();
    }
}
