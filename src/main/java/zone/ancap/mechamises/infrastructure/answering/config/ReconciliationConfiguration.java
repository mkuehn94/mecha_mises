package zone.ancap.mechamises.infrastructure.answering.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.port.out.ReadingAllowance;
import zone.ancap.mechamises.application.answering.port.out.ReplyChecks;
import zone.ancap.mechamises.application.answering.service.ReconcileReplies;
import zone.ancap.mechamises.application.answering.service.ReviewDrafts;

@Configuration
class ReconciliationConfiguration {
    @Bean
    ReconcileReplies reconcileReplies(
            ReplyChecks checks, Operations ops, ReadingAllowance budget, ReviewDrafts review) {
        return new ReconcileReplies(checks, ops::current, budget, review::reconcile, Clock.systemUTC());
    }

    @Bean
    AutomaticChecks automaticChecks(ReconcileReplies replies, ReviewDrafts review) {
        return new AutomaticChecks(replies, review);
    }

    record AutomaticChecks(ReconcileReplies replies, ReviewDrafts review) {
        @Scheduled(fixedDelay = 10000)
        void tick() {
            synchronized (review) {
                replies.next();
            }
        }
    }
}
