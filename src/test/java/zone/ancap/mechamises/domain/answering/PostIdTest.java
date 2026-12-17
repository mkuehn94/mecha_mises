package zone.ancap.mechamises.domain.answering;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PostIdTest {

    @Test
    void rejectsAnIdWithoutContent() {
        assertThatThrownBy(() -> new PostId(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PostId(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
