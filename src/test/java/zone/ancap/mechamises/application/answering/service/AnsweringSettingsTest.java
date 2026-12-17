package zone.ancap.mechamises.application.answering.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import zone.ancap.mechamises.domain.answering.Triage;

class AnsweringSettingsTest {
    @ParameterizedTest
    @CsvSource({
        "FEWEST_WORDS, 1, 50",
        "MOST_CHARACTERS, 50, 25000",
        "OPENING_LENGTH, 50, 2000",
        "MAX_REPLY_LENGTH, 50, 25000",
        "MOST_TRIES, 1, 20",
        "REVIEW_HOURS, 1, 720"
    })
    void acceptsExactlyTheAdvertisedRange(AnsweringSetting setting, int min, int max) {
        assertThat(setting.smallest()).isEqualTo(min);
        assertThat(setting.largest()).isEqualTo(max);
        assertThat(setting.accepts(min - 1)).isFalse();
        assertThat(setting.accepts(min)).isTrue();
        assertThat(setting.accepts(max)).isTrue();
        assertThat(setting.accepts(max + 1)).isFalse();
    }

    @Test
    void appliesEachSettingInItsOwnUnit() {
        var settings = AnsweringSettings.from(Map.of(
                AnsweringSetting.FEWEST_WORDS, 3,
                AnsweringSetting.MOST_CHARACTERS, 5000,
                AnsweringSetting.OPENING_LENGTH, 150,
                AnsweringSetting.MAX_REPLY_LENGTH, 280,
                AnsweringSetting.MOST_TRIES, 2,
                AnsweringSetting.REVIEW_HOURS, 24));

        assertThat(settings).isEqualTo(new AnsweringSettings(new Triage(3, 5000), 150, 280, 2, Duration.ofHours(24)));
    }
}
