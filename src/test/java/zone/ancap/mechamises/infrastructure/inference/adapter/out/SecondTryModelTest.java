package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.inference.service.IncompleteAnswerException;
import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.inference.ModelRequest;
import zone.ancap.mechamises.domain.inference.Purpose;

class SecondTryModelTest {

    private static final ModelRequest REQUEST = new ModelRequest(Purpose.REPLY, "some-model", "Do it.", "input", 100);
    private static final Completion ANSWER = new Completion("Yes.", 10, 2, BigDecimal.ZERO);

    private final Deque<Object> outcomes = new ArrayDeque<>();
    private final SecondTryModel model = new SecondTryModel(request -> {
        if (outcomes.pop() instanceof RuntimeException problem) {
            throw problem;
        }
        return ANSWER;
    });

    @Test
    void triesOnceMoreWhenAnAnswerBreaksOff() {
        outcomes.addAll(List.of(incomplete(), ANSWER));

        assertThat(model.complete(REQUEST)).isEqualTo(ANSWER);
    }

    @Test
    void givesUpAfterTheSecondTry() {
        outcomes.addAll(List.of(incomplete(), incomplete(), ANSWER));

        assertThatThrownBy(() -> model.complete(REQUEST)).isInstanceOf(IncompleteAnswerException.class);
        assertThat(outcomes).hasSize(1);
    }

    /** During an outage the bot must not keep spending money. */
    @Test
    void doesNotTryAgainWhenTheServiceIsDown() {
        outcomes.addAll(List.of(new ModelUnavailableException("down"), ANSWER));

        assertThatThrownBy(() -> model.complete(REQUEST)).hasMessage("down");
        assertThat(outcomes).hasSize(1);
    }

    private static IncompleteAnswerException incomplete() {
        return new IncompleteAnswerException("broken off", BigDecimal.ZERO);
    }
}
