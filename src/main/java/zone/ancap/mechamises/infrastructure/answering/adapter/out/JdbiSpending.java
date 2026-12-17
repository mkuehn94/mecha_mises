package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.math.BigDecimal;
import java.util.ConcurrentModificationException;
import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.policy.port.in.Spending;
import zone.ancap.mechamises.domain.policy.SpendingPlan;
import zone.ancap.mechamises.infrastructure.answering.config.LimitProperties;
import zone.ancap.mechamises.infrastructure.answering.config.XPrices;

@Component
public record JdbiSpending(Jdbi db, LimitProperties defaults, XPrices prices) implements Spending {
    public SpendingPlan current() {
        return db.withHandle(h -> h.createQuery("SELECT * FROM spending_plan ORDER BY version DESC LIMIT 1")
                .map((r, c) -> new SpendingPlan(
                        r.getLong(1),
                        r.getInt(2),
                        r.getInt(3),
                        r.getInt(4),
                        r.getInt(5),
                        r.getInt(6),
                        r.getBigDecimal(7),
                        r.getBigDecimal(8),
                        r.getBigDecimal(9),
                        r.getBigDecimal(10),
                        r.getBigDecimal(11),
                        r.getBigDecimal(12)))
                .findOne()
                .orElseGet(this::initial));
    }

    private SpendingPlan initial() {
        return new SpendingPlan(
                0,
                defaults.draftsPerHour(),
                defaults.draftsPerDay(),
                defaults.paidMentionsPerAuthorPerDay(),
                Math.toIntExact(defaults.authorCooldown().toSeconds()),
                defaults.pendingDrafts(),
                defaults.dailyInferenceBudget(),
                defaults.dailyXBudget(),
                new BigDecimal("0.01"),
                prices.ownRead(),
                prices.otherPost(),
                prices.reply());
    }

    public void update(SpendingPlan p, String actor) {
        db.useHandle(h -> {
            int rows = h.execute(
                    """
 INSERT INTO spending_plan SELECT ?,?,?,?,?,?,?,?,?,?,?,?,?,?
 WHERE COALESCE((SELECT max(version) FROM spending_plan),0)=?
 """,
                    p.version() + 1,
                    p.draftsPerHour(),
                    p.draftsPerDay(),
                    p.authorPerDay(),
                    p.cooldownSeconds(),
                    p.pending(),
                    p.inferenceBudget().toPlainString(),
                    p.xBudget().toPlainString(),
                    p.modelReserve().toPlainString(),
                    p.ownRead().toPlainString(),
                    p.otherPost().toPlainString(),
                    p.reply().toPlainString(),
                    actor,
                    System.currentTimeMillis(),
                    p.version());
            if (rows != 1) throw new ConcurrentModificationException();
        });
    }
}
