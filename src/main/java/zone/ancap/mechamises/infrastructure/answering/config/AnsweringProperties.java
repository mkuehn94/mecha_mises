package zone.ancap.mechamises.infrastructure.answering.config;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import zone.ancap.mechamises.application.answering.service.AnsweringSetting;

/** The settings for answering to start with, until the operator changes them. Lengths are in characters. */
@ConfigurationProperties("mecha-mises.answering")
public record AnsweringProperties(
        int fewestWords, int mostCharacters, int openingLength, int maxReplyLength, int mostTries, int reviewHours) {

    Map<AnsweringSetting, Integer> toValues() {
        return Map.of(
                AnsweringSetting.FEWEST_WORDS, fewestWords,
                AnsweringSetting.MOST_CHARACTERS, mostCharacters,
                AnsweringSetting.OPENING_LENGTH, openingLength,
                AnsweringSetting.MAX_REPLY_LENGTH, maxReplyLength,
                AnsweringSetting.MOST_TRIES, mostTries,
                AnsweringSetting.REVIEW_HOURS, reviewHours);
    }
}
