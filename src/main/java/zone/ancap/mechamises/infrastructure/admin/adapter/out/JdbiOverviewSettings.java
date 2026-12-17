package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import java.util.ConcurrentModificationException;
import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.admin.port.in.OverviewSettings;
import zone.ancap.mechamises.domain.admin.OverviewPolicy;

@Component
record JdbiOverviewSettings(Jdbi db) implements OverviewSettings {
    @Override
    public OverviewPolicy current() {
        return db.withHandle(h -> h.createQuery("SELECT * FROM active_overview_setting")
                .map((r, ctx) -> new OverviewPolicy(
                        r.getString("account_id"),
                        r.getLong("version"),
                        r.getInt("refresh_seconds"),
                        r.getInt("page_size"),
                        r.getInt("retention_days")))
                .one());
    }

    @Override
    public OverviewPolicy save(OverviewPolicy settings, String actor) {
        return db.inTransaction(h -> {
            int rows = h.execute(
                    """
                INSERT INTO overview_setting(x_account_id,version,refresh_seconds,page_size,retention_days,changed_by,changed_at)
                SELECT account_id,version+1,?,?,?,?,? FROM active_overview_setting WHERE account_id=? AND version=?
                """,
                    settings.refreshSeconds(),
                    settings.pageSize(),
                    settings.retentionDays(),
                    actor,
                    System.currentTimeMillis(),
                    settings.account(),
                    settings.version());
            if (rows != 1) throw new ConcurrentModificationException();
            return current();
        });
    }

    @Override
    public void prune(java.time.Instant now) {
        db.useTransaction(h -> {
            int days = current().retentionDays();
            if (days == 0) return;
            ClosedLogs.remove(h, now.minus(java.time.Duration.ofDays(days)).toEpochMilli());
        });
    }
}
