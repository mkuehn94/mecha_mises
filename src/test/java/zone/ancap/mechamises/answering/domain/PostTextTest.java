package zone.ancap.mechamises.answering.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PostTextTest {

    @Test
    void countsOnlyWordsTheAuthorWrote() {
        assertThat(new PostText("@mecha_mises is tax theft? https://t.co/abc").wordCount())
                .isEqualTo(3);
        assertThat(new PostText("@mecha_mises ?! 🤡").wordCount()).isZero();
        assertThat(new PostText("").wordCount()).isZero();
    }

    @Test
    void keepsOnlyTheOpeningOfALongText() {
        assertThat(new PostText("Why is inflation bad?").opening(3)).isEqualTo(new PostText("Why"));
    }

    @Test
    void keepsAShortTextWhole() {
        PostText text = new PostText("Why?");

        assertThat(text.opening(4)).isEqualTo(text);
        assertThat(text.opening(2000)).isEqualTo(text);
    }

    @Test
    void neverCutsACharacterInHalf() {
        assertThat(new PostText("🤡🤡🤡").opening(2)).isEqualTo(new PostText("🤡🤡"));
    }
}
