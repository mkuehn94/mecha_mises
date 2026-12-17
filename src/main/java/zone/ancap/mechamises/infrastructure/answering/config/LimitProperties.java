package zone.ancap.mechamises.infrastructure.answering.config;

import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import zone.ancap.mechamises.domain.policy.Limits;
import zone.ancap.mechamises.domain.policy.Usd;

/** The limits to start with, until the operator changes them. Budgets are in US dollars. */
@ConfigurationProperties("mecha-mises.limits")
public record LimitProperties(
        int draftsPerHour,
        int draftsPerDay,
        int paidMentionsPerAuthorPerDay,
        Duration authorCooldown,
        int pendingDrafts,
        BigDecimal dailyInferenceBudget,
        BigDecimal dailyXBudget) {

    Limits toLimits() {
        return new Limits(
                draftsPerHour,
                draftsPerDay,
                paidMentionsPerAuthorPerDay,
                authorCooldown,
                pendingDrafts,
                new Usd(dailyInferenceBudget),
                new Usd(dailyXBudget));
    }
}
