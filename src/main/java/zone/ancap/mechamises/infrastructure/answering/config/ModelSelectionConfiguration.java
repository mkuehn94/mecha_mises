package zone.ancap.mechamises.infrastructure.answering.config;

import java.time.Clock;
import org.jdbi.v3.core.Jdbi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.application.inference.port.in.ModelSelection;
import zone.ancap.mechamises.application.inference.port.out.ModelCatalog;
import zone.ancap.mechamises.application.inference.service.ConfigureModels;
import zone.ancap.mechamises.domain.inference.ModelAssignments;
import zone.ancap.mechamises.infrastructure.inference.adapter.out.JdbiModelHistory;
import zone.ancap.mechamises.infrastructure.inference.adapter.out.OpenAiModelCatalog;
import zone.ancap.mechamises.infrastructure.inference.config.InferenceProperties;

@Configuration
class ModelSelectionConfiguration {
    @Bean
    ModelCatalog modelCatalog(InferenceProperties properties) {
        return new OpenAiModelCatalog(properties);
    }

    @Bean
    ModelSelection modelSelection(ModelCatalog catalog, Jdbi db, ModelProperties models) {
        var defaults = new ModelAssignments(
                models.classification().model(),
                models.searchTerms().model(),
                models.reply().model(),
                models.reply().model());
        return new ConfigureModels(catalog, new JdbiModelHistory(db, defaults), Clock.systemUTC());
    }
}
