package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import java.time.Instant;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.inference.port.out.ModelHistory;
import zone.ancap.mechamises.domain.inference.ModelAssignments;

public record JdbiModelHistory(Jdbi db, ModelAssignments defaults) implements ModelHistory {
    @Override
    public Version latest() {
        return db.withHandle(handle -> handle.createQuery("""
            SELECT version, classification, search_terms, reply, review
              FROM model_assignment ORDER BY version DESC LIMIT 1
            """)
                .map((row, ctx) -> new Version(
                        row.getLong("version"),
                        new ModelAssignments(
                                row.getString("classification"), row.getString("search_terms"),
                                row.getString("reply"), row.getString("review"))))
                .findOne()
                .orElseGet(() -> new Version(0, defaults)));
    }

    @Override
    public void save(long previous, ModelAssignments models, String by, Instant at) {
        db.useHandle(handle -> handle.createUpdate("""
            INSERT INTO model_assignment(version, classification, search_terms, reply, review, changed_by, changed_at)
            VALUES (:version, :classification, :searchTerms, :reply, :review, :by, :at)
            """)
                .bind("version", previous + 1)
                .bind("classification", models.classification())
                .bind("searchTerms", models.searchTerms())
                .bind("reply", models.reply())
                .bind("review", models.review())
                .bind("by", by)
                .bind("at", at.toEpochMilli())
                .execute());
    }
}
