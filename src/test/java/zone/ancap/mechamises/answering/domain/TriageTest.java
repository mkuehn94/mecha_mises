package zone.ancap.mechamises.answering.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.answering.domain.Assessment.Ignore;
import zone.ancap.mechamises.answering.domain.Assessment.Unsure;
import zone.ancap.mechamises.answering.domain.Assessment.WorthAnswering;

class TriageTest {

    private static final Triage TRIAGE = new Triage(3, 60);
    private static final Optional<ParentPost> NO_PARENT = Optional.empty();
    private static final Optional<ParentPost> PARENT =
            Optional.of(new ParentPost(new PostId("1000"), new PostText("Rent control works.")));

    @Test
    void ignoresAQuestionThatXTaggedTheBotOnByItself() {
        Mention question = mention("@mecha_mises is tax theft?", PARENT);
        Mention taggedByX = new Mention(
                question.id(), question.author(), question.text(), question.language(), question.parent(), false);

        assertThat(TRIAGE.assess(taggedByX)).isEqualTo(new Ignore(IgnoreReason.NOT_ADDRESSED));
    }

    @Test
    void answersAnOrdinaryQuestion() {
        assertThat(TRIAGE.assess(mention("@mecha_mises is tax theft?", NO_PARENT)))
                .isEqualTo(new WorthAnswering());
    }

    @Test
    void ignoresATagWithoutAnyWords() {
        assertThat(TRIAGE.assess(mention("@mecha_mises 🤡", NO_PARENT)))
                .isEqualTo(new Ignore(IgnoreReason.NOTHING_ASKED));
    }

    @Test
    void isUnsureAboutABareTagUnderAnotherPost() {
        assertThat(TRIAGE.assess(mention("@mecha_mises ?", PARENT))).isEqualTo(new Unsure());
    }

    @Test
    void isUnsureAboutVeryFewWords() {
        assertThat(TRIAGE.assess(mention("@mecha_mises fart", NO_PARENT))).isEqualTo(new Unsure());
    }

    @Test
    void isUnsureAboutAnUnusuallyLongPost() {
        String filibuster = "@mecha_mises " + "and another thing ".repeat(10);

        assertThat(TRIAGE.assess(mention(filibuster, NO_PARENT))).isEqualTo(new Unsure());
    }

    private static Mention mention(String text, Optional<ParentPost> parent) {
        return new Mention(new PostId("1001"), new AuthorId("42"), new PostText(text), Language.ENGLISH, parent, true);
    }
}
