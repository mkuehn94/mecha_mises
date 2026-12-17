package zone.ancap.mechamises.infrastructure.inference.config;

import zone.ancap.mechamises.application.inference.port.in.ModelPreferences;
import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.inference.ModelRequest;
import zone.ancap.mechamises.infrastructure.inference.adapter.out.JdbiProviderSettings;
import zone.ancap.mechamises.infrastructure.inference.adapter.out.OpenAiLanguageModel;

final class RuntimeModel implements LanguageModel {
    private final JdbiProviderSettings provider;
    private final ModelPreferences preferences;
    private InferenceProperties active;
    private LanguageModel client;

    RuntimeModel(JdbiProviderSettings provider, ModelPreferences preferences) {
        this.provider = provider;
        this.preferences = preferences;
    }

    public Completion complete(ModelRequest request) {
        return client().complete(request);
    }

    private synchronized LanguageModel client() {
        var settings = provider.properties();
        if (settings.apiKey().isBlank()) throw new ModelUnavailableException("No inference key configured");
        if (active != settings) {
            client = new OpenAiLanguageModel(
                    settings, () -> preferences.current().blockedProviders());
            active = settings;
        }
        return client;
    }
}
