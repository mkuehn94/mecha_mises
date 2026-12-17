package zone.ancap.mechamises.domain.answering;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LanguageTest {
    @Test
    void defaultsToEnglishAndIgnoresHandlesAndUrls() {
        assertThat(Language.detect("@der https://x.com/warum ?", null)).isEqualTo(Language.ENGLISH);
        assertThat(Language.detect("Capital?", "fr")).isEqualTo(Language.ENGLISH);
        assertThat(Language.detect("Inflation?", "de")).isEqualTo(Language.GERMAN);
    }

    @Test
    void detectsDominantLanguageAndBreaksTiesInEnglish() {
        assertThat(Language.detect("Wie funktioniert das, please?", "en")).isEqualTo(Language.GERMAN);
        assertThat(Language.detect("What is Geld?", "de")).isEqualTo(Language.ENGLISH);
        assertThat(Language.detect("Warum? Why?", "de")).isEqualTo(Language.ENGLISH);
    }
}
