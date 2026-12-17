package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.service.AnswerMentions;
import zone.ancap.mechamises.application.answering.service.PollingPace;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;

/** Runs one round after another. The pause starts when a round ends, so two rounds never overlap. */
public class MentionPolling implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(MentionPolling.class);

    private final AnswerMentions answerMentions;
    private PollingPace pace;
    private Operations operations;
    private long revision = -1;
    private volatile Instant next = Instant.MIN;
    private volatile boolean running;
    private volatile boolean failed;

    public record Schedule(String state, Long nextAt) {}

    public Schedule schedule() {
        var policy = operations.current();
        if (policy.stopped()) return new Schedule("stopped", null);
        if (!policy.polling()) return new Schedule("paused", null);
        if (policy.account().isBlank()) return new Schedule("disconnected", null);
        if (running) return new Schedule("running", null);
        var due = next;
        if (due.equals(Instant.MIN) || revision != policy.version()) return new Schedule("ready", null);
        return new Schedule(failed ? "backoff" : "waiting", due.toEpochMilli());
    }

    public MentionPolling(AnswerMentions answers, Operations operations) {
        this.operations = operations;
        this.answerMentions = answers;
    }

    public MentionPolling(AnswerMentions answerMentions, PollingPace pace) {
        this.answerMentions = answerMentions;
        this.pace = pace;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addFixedDelayTask(this::tick, java.time.Duration.ofSeconds(1));
    }

    void poll() {
        running = true;
        failed = true;
        try {
            answerMentions.run();
            failed = false;
            pace.succeeded();
        } catch (ServiceUnavailableException e) {
            pace.failed();
            log.warn("{}. Nothing is read or answered until the next try in {}", e.getMessage(), pace.pause(), e);
        } catch (RuntimeException e) {
            pace.failed();
            log.error("A round failed unexpectedly. Next try in {}", pace.pause(), e);
        } finally {
            next = Instant.now().plus(pace.pause());
            running = false;
        }
    }

    void tick() {
        var policy = operations.current();
        if (policy.stopped() || !policy.polling()) return;
        if (revision != policy.version()) {
            revision = policy.version();
            pace = new PollingPace(
                    java.time.Duration.ofSeconds(policy.intervalSeconds()),
                    java.time.Duration.ofSeconds(policy.maxPauseSeconds()));
            next = Instant.MIN;
        }
        if (Instant.now().isBefore(next)) return;
        poll();
    }
}
