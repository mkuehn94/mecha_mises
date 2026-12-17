package zone.ancap.mechamises.inference.adapter;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.inference.application.LanguageModel;

/** Connects the inference context to the model service. */
@Configuration
@EnableConfigurationProperties(InferenceProperties.class)
class InferenceConfiguration {

    @Bean
    LanguageModel languageModel(InferenceProperties properties) {
        return new OpenAiLanguageModel(properties);
    }
}
