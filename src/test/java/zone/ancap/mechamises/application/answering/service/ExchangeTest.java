package zone.ancap.mechamises.application.answering.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ExchangeTest {
    private static final List<Exchange> NEWEST_FIRST =
            List.of(new Exchange("Why?", "Because."), new Exchange("What is money?", "A medium of exchange."));

    @Test
    void writesTheConversationDownInTheOrderItHappened() {
        assertThat(Exchange.transcript(NEWEST_FIRST, 2000).value()).isEqualTo("""
                User: What is money?
                Mecha Mises: A medium of exchange.
                User: Why?
                Mecha Mises: Because.""");
    }

    @Test
    void leavesOutTheOldestPostsIfTheConversationIsTooLong() {
        assertThat(Exchange.transcript(NEWEST_FIRST, 40).value()).isEqualTo("User: Why?\nMecha Mises: Because.");
    }

    @Test
    void alwaysKeepsTheAnswerTheQuestionIsAbout() {
        assertThat(Exchange.transcript(NEWEST_FIRST, 5).value()).isEqualTo("Mecha Mises: Because.");
    }
}
