package zone.ancap.mechamises.infrastructure.answering.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import zone.ancap.mechamises.application.answering.service.AnswerMentions;
import zone.ancap.mechamises.application.answering.service.PollingPace;
import zone.ancap.mechamises.application.answering.service.ReviewDrafts;
import zone.ancap.mechamises.infrastructure.answering.adapter.in.MentionPolling;

/** Starts looking for mentions on a timer, unless that is switched off. */
@Configuration
@EnableScheduling
@ConditionalOnProperty("mecha-mises.polling.enabled")
public class PollingConfiguration {

    /** Drafts expire on time even if nobody opens the page, because they count towards a limit. */
    @Bean
    SchedulingConfigurer draftExpiry(ReviewDrafts reviewDrafts) {
        return registrar -> registrar.addFixedDelayTask(reviewDrafts::expireOverdue, Duration.ofMinutes(1));
    }

    @Bean
    MentionPolling mentionPolling(
            AnswerMentions answerMentions,
            @Value("${mecha-mises.polling.interval}") Duration interval,
            @Value("${mecha-mises.polling.longest-pause}") Duration longestPause) {
        return new MentionPolling(answerMentions, new PollingPace(interval, longestPause));
    }
}
