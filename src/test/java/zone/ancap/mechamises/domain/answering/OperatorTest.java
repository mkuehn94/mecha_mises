package zone.ancap.mechamises.domain.answering;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class OperatorTest {

    @Test
    void rejectsANameWithoutContent() {
        assertThatThrownBy(() -> new Operator(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Operator(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
