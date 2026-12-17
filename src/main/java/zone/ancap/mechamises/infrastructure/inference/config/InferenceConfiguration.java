package zone.ancap.mechamises.infrastructure.inference.config;

import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.infrastructure.inference.adapter.out.CostRecordingModel;
import zone.ancap.mechamises.infrastructure.inference.adapter.out.OpenAiLanguageModel;
import zone.ancap.mechamises.infrastructure.inference.adapter.out.SecondTryModel;

/** Connects the inference context to the model service. */
@Configuration
@EnableConfigurationProperties(InferenceProperties.class)
public class InferenceConfiguration {

    @Bean
    LanguageModel languageModel(InferenceProperties properties, Expenses expenses) {
        LanguageModel model = new OpenAiLanguageModel(properties);
        return new SecondTryModel(new CostRecordingModel(model, expenses, Clock.systemUTC()));
    }
}
