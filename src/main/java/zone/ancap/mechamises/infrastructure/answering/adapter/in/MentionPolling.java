package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.TriggerContext;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import zone.ancap.mechamises.application.answering.service.AnswerMentions;
import zone.ancap.mechamises.application.answering.service.PollingPace;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;

/** Runs one round after another. The pause starts when a round ends, so two rounds never overlap. */
public class MentionPolling implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(MentionPolling.class);

    private final AnswerMentions answerMentions;
    private final PollingPace pace;

    public MentionPolling(AnswerMentions answerMentions, PollingPace pace) {
        this.answerMentions = answerMentions;
        this.pace = pace;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::poll, this::nextRound);
    }

    void poll() {
        try {
            answerMentions.run();
            pace.succeeded();
        } catch (ServiceUnavailableException e) {
            pace.failed();
            log.warn("{}. Nothing is read or answered until the next try in {}", e.getMessage(), pace.pause(), e);
        } catch (RuntimeException e) {
            pace.failed();
            log.error("A round failed unexpectedly. Next try in {}", pace.pause(), e);
        }
    }

    private Instant nextRound(TriggerContext context) {
        Instant lastRound = context.lastCompletion();
        return lastRound == null ? Instant.now() : lastRound.plus(pace.pause());
    }
}
