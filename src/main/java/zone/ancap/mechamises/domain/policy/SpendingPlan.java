package zone.ancap.mechamises.domain.policy;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

public record SpendingPlan(
        long version,
        int draftsPerHour,
        int draftsPerDay,
        int authorPerDay,
        int cooldownSeconds,
        int pending,
        BigDecimal inferenceBudget,
        BigDecimal xBudget,
        BigDecimal modelReserve,
        BigDecimal ownRead,
        BigDecimal otherPost,
        BigDecimal reply) {
    public SpendingPlan {
        for (var value : List.of(inferenceBudget, xBudget, modelReserve, ownRead, otherPost, reply)) {
            if (value.signum() < 0 || value.scale() > 9 || value.compareTo(BigDecimal.valueOf(1000000)) > 0)
                throw new IllegalArgumentException("Invalid USD amount");
        }
        if (modelReserve.signum() == 0) throw new IllegalArgumentException("Reserve must be positive");
        if (Math.min(Math.min(draftsPerHour, draftsPerDay), Math.min(authorPerDay, Math.min(cooldownSeconds, pending)))
                < 0) throw new IllegalArgumentException("Negative limit");
    }

    public Limits limits() {
        return new Limits(
                draftsPerHour,
                draftsPerDay,
                authorPerDay,
                Duration.ofSeconds(cooldownSeconds),
                pending,
                new Usd(inferenceBudget),
                new Usd(xBudget));
    }
}
