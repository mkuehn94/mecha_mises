package zone.ancap.mechamises.application.inference.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ModelUnavailableExceptionTest {
    @Test
    void interruptedAnswersReportTheActualChargeEvenThoughTheAnswerFailed() {
        var cost = new BigDecimal("0.000123456");
        var failure = new IncompleteAnswerException("truncated", cost);

        assertThat(failure).isInstanceOf(ModelUnavailableException.class).hasMessage("truncated");
        assertThat(failure.costInUsd()).isEqualTo(cost);
    }

    @Test
    void transportFailuresRetainTheOriginalCause() {
        var timeout = new IOException("timeout");
        assertThat(new ModelUnavailableException("unavailable", timeout))
                .hasMessage("unavailable")
                .hasCause(timeout);
    }
}
