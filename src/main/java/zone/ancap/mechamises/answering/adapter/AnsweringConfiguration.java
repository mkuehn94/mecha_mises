package zone.ancap.mechamises.answering.adapter;

import java.util.Map;
import org.jdbi.v3.core.Jdbi;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.answering.application.Drafts;
import zone.ancap.mechamises.answering.application.IgnoredMentions;
import zone.ancap.mechamises.answering.application.Literature;
import zone.ancap.mechamises.answering.domain.Language;
import zone.ancap.mechamises.inference.application.LanguageModel;
import zone.ancap.mechamises.knowledge.application.FindPassages;

/** Connects the answering context to the services it needs. */
@Configuration
@EnableConfigurationProperties(ModelProperties.class)
class AnsweringConfiguration {

    @Bean
    Literature literature(
            @Qualifier("germanPassages") FindPassages germanPassages,
            @Qualifier("englishPassages") FindPassages englishPassages) {
        return new WikiLiterature(Map.of(Language.GERMAN, germanPassages, Language.ENGLISH, englishPassages));
    }

    @Bean
    ModelJobs modelJobs(LanguageModel model, ModelProperties properties) {
        ModelSettings settings = properties.toSettings();
        return new ModelJobs(model, () -> settings);
    }

    @Bean
    Drafts drafts(Jdbi jdbi) {
        return new JdbiDrafts(jdbi);
    }

    @Bean
    IgnoredMentions ignoredMentions(Jdbi jdbi) {
        return new JdbiIgnoredMentions(jdbi);
    }
}
