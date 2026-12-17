package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.domain.inference.Completion;

class ModelReviewerTest {
    private static final List<Source> SOURCES = List.of(new Source("Price Theory", "Evidence."));

    private static Completion response(String text) {
        return new Completion(text, 10, 20, new BigDecimal("0.02"));
    }

    @Test
    void onlyAcceptsExplicitResolutionCitingAnActualTitle() {
        var answer = ModelReviewer.parse(
                "prior", "verifier", response("RESOLVED\nReply\nPrice Theory explains the effect."), SOURCES);
        assertThat(answer.supported()).isTrue();
        assertThat(answer.model()).isEqualTo("verifier");
        assertThat(answer.sources()).isEqualTo(SOURCES);
        assertThat(answer.reply()).isEqualTo("Reply");
        assertThat(answer.cost()).isEqualByComparingTo("0.02");
    }

    @Test
    void defersOnInventedTitlesAmbiguityAndMalformedText() {
        for (String text : List.of(
                "RESOLVED\nReply\nInvented title",
                "DEFER",
                "RESOLVED\nReply\nPrice Theory\nBut maybe not",
                "RESOLVED\nIGNORE\nPrice Theory",
                "unsure\nReply\nPrice Theory")) {
            var answer = ModelReviewer.parse("prior", "verifier", response(text), SOURCES);
            assertThat(answer.supported()).isFalse();
            assertThat(answer.reply()).isEqualTo("prior");
            assertThat(answer.cost()).isEqualByComparingTo("0.02");
        }
    }
}
