package zone.ancap.mechamises.infrastructure.answering.config;

import java.time.Clock;
import java.time.Duration;
import org.jdbi.v3.core.Jdbi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.service.AnswerMentions;
import zone.ancap.mechamises.application.answering.service.ReviewDrafts;
import zone.ancap.mechamises.infrastructure.answering.adapter.in.MentionPolling;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiQueueExpiry;

/** Starts looking for mentions on a timer, unless that is switched off. */
@Configuration
@EnableScheduling
public class PollingConfiguration {

    /** Drafts expire on time even if nobody opens the page, because they count towards a limit. */
    @Bean
    SchedulingConfigurer draftExpiry(ReviewDrafts reviewDrafts, Operations operations, Jdbi db) {
        var expiry = new JdbiQueueExpiry(db, operations, Clock.systemUTC());
        return registrar -> registrar.addFixedDelayTask(
                () -> {
                    synchronized (reviewDrafts) {
                        expiry.run();
                        reviewDrafts.expireOverdue();
                    }
                },
                Duration.ofMinutes(1));
    }

    @Bean
    MentionPolling mentionPolling(AnswerMentions answerMentions, Operations ops) {
        return new MentionPolling(answerMentions, ops);
    }
}
