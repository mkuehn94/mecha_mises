package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import zone.ancap.mechamises.application.answering.service.AnswerMentions;
import zone.ancap.mechamises.application.answering.service.PollingPace;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;

@ExtendWith(OutputCaptureExtension.class)
class MentionPollingTest {

    private final AnswerMentions answerMentions = mock();
    private final PollingPace pace = new PollingPace(Duration.ofMinutes(1), Duration.ofHours(1));
    private final MentionPolling polling = new MentionPolling(answerMentions, pace);

    @Test
    void reportsTheNextRetryAfterAnOutage() {
        var ops = mock(zone.ancap.mechamises.application.answering.port.in.Operations.class);
        org.mockito.Mockito.when(ops.current())
                .thenReturn(new zone.ancap.mechamises.domain.answering.RunPolicy(
                        "1", 0, true, false, false, 60, 3600, 100, 5, 24, 5));
        var job = new MentionPolling(answerMentions, ops);
        assertThat(job.schedule().state()).isEqualTo("ready");
        doThrow(new ServiceUnavailableException("wiki", null))
                .when(answerMentions)
                .run();
        long start = System.currentTimeMillis();
        job.tick();
        assertThat(job.schedule().state()).isEqualTo("backoff");
        assertThat(job.schedule().nextAt()).isGreaterThanOrEqualTo(start + 120000);
    }

    @Test
    void slowsDownDuringAnOutageAndRecovers(CapturedOutput output) {
        doThrow(new ServiceUnavailableException("wiki", null))
                .when(answerMentions)
                .run();
        polling.poll();
        assertThat(pace.pause()).isEqualTo(Duration.ofMinutes(2));
        assertThat(output).contains("Unavailable: wiki", "PT2M");

        doNothing().when(answerMentions).run();
        polling.poll();
        assertThat(pace.pause()).isEqualTo(Duration.ofMinutes(1));
    }

    @Test
    void survivesABugAndSlowsDownToo(CapturedOutput output) {
        doThrow(new IllegalStateException("a bug")).when(answerMentions).run();

        polling.poll();

        assertThat(pace.pause()).isEqualTo(Duration.ofMinutes(2));
        assertThat(output).contains("ERROR", "a bug");
    }
}
