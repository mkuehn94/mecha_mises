package zone.ancap.mechamises.answering.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ReplyTextTest {

    @Test
    void acceptsTextThatFitsTheLimit() {
        ReplyText text = ReplyText.fitting("Taxation is theft.", 280);

        assertThat(text.value()).isEqualTo("Taxation is theft.");
    }

    @Test
    void acceptsTextExactlyAsLongAsTheLimit() {
        ReplyText text = ReplyText.fitting("12345", 5);

        assertThat(text.length()).isEqualTo(5);
    }

    @Test
    void rejectsTextLongerThanTheLimit() {
        assertThatThrownBy(() -> ReplyText.fitting("123456", 5))
                .isInstanceOf(ReplyTooLongException.class)
                .hasMessage("The reply has 6 characters, but at most 5 are allowed");
    }

    @Test
    void countsCharactersTheWayAReaderDoes() {
        assertThat(new ReplyText("Größe").length()).isEqualTo(5);
        assertThat(new ReplyText("5 €").length()).isEqualTo(3);
        assertThat(new ReplyText("𝄞").length()).isEqualTo(1);
    }

    @Test
    void ignoresWhitespaceAroundTheText() {
        ReplyText text = ReplyText.fitting("  Sound money.\n", 12);

        assertThat(text.value()).isEqualTo("Sound money.");
    }

    @Test
    void rejectsTextWithoutContent() {
        assertThatThrownBy(() -> new ReplyText("  \n")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReplyText(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
