package zone.ancap.mechamises.infrastructure.answering.config;

import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.Scheduled;
import zone.ancap.mechamises.application.answering.port.in.*;
import zone.ancap.mechamises.application.answering.port.out.*;
import zone.ancap.mechamises.application.answering.service.*;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.LiveDelivery;

@Configuration
class CaseConfiguration {
    @Bean
    ReviewCases reviewCases(
            Cases cases,
            CaseReviewer model,
            Operations operations,
            AnsweringSettings.Provider settings,
            LimitReport limits,
            ReviewDrafts review) {
        return new ReviewCases(
                cases,
                model,
                operations,
                settings,
                limits,
                (version, draft) -> LiveDelivery.automatically(
                        version,
                        () -> review.requestPublication(
                                draft.id(), new Operator("automatic"), draft.version(), UUID.randomUUID(), false)),
                Clock.systemUTC());
    }

    @Bean
    Timer caseTimer(ReviewCases review) {
        return new Timer(review);
    }

    record Timer(ReviewCases review) {
        @Scheduled(fixedDelay = 60000)
        void tick() {
            review.next();
        }
    }
}
