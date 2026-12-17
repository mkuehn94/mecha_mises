package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.util.ConcurrentModificationException;
import java.util.List;
import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.inference.port.in.ModelPreferences;
import zone.ancap.mechamises.domain.inference.ModelInstructions;
import zone.ancap.mechamises.infrastructure.answering.config.ModelProperties;
import zone.ancap.mechamises.infrastructure.inference.config.InferenceProperties;

@Component
public class JdbiModelPreferences implements ModelPreferences {
    private final Jdbi db;
    private final ModelInstructions defaults;

    public JdbiModelPreferences(Jdbi db, ModelProperties models, InferenceProperties inference) {
        this.db = db;
        var jobs = models.toSettings();
        defaults = new ModelInstructions(
                0,
                jobs.classification().instructions(),
                jobs.searchTerms().instructions(),
                inference.blockedProviders());
    }

    @Override
    public ModelInstructions current() {
        return db.withHandle(h -> h.createQuery("SELECT * FROM model_instructions ORDER BY version DESC LIMIT 1")
                .map((row, ctx) -> {
                    String providers = row.getString("blocked_providers");
                    return new ModelInstructions(
                            row.getLong("version"),
                            row.getString("classification"),
                            row.getString("search_terms"),
                            providers.isEmpty() ? List.of() : List.of(providers.split(",")));
                })
                .findOne()
                .orElse(defaults));
    }

    @Override
    public ModelInstructions save(ModelInstructions change, String actor) {
        int saved = db.withHandle(h -> h.execute(
                """
            INSERT INTO model_instructions(version,classification,search_terms,blocked_providers,changed_by,changed_at)
            SELECT ?,?,?,?,?,? WHERE COALESCE((SELECT MAX(version) FROM model_instructions),0)=?
            """,
                change.version() + 1,
                change.classification(),
                change.searchTerms(),
                String.join(",", change.blockedProviders()),
                actor,
                System.currentTimeMillis(),
                change.version()));
        if (saved == 0) throw new ConcurrentModificationException();
        return new ModelInstructions(
                change.version() + 1, change.classification(), change.searchTerms(), change.blockedProviders());
    }
}
