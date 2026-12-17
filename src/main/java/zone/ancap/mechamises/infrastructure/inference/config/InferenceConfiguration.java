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
    LanguageModel languageModel(
            InferenceProperties properties,
            zone.ancap.mechamises.application.inference.port.in.ModelPreferences preferences,
            Expenses expenses,
            zone.ancap.mechamises.application.audit.port.out.ModelBudget budget) {
        LanguageModel model =
                new OpenAiLanguageModel(properties, () -> preferences.current().blockedProviders());
        var recording = new CostRecordingModel(model, expenses, Clock.systemUTC());
        return new SecondTryModel(request -> budget.reserveModel(() -> recording.complete(request)));
    }
}
