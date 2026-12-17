package zone.ancap.mechamises.infrastructure.inference.config;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How to reach the model service. Any service that speaks the OpenAI protocol will do.
 *
 * @param blockedProviders companies that must not run the models, if the service passes requests on to several
 */
@ConfigurationProperties("mecha-mises.inference")
public record InferenceProperties(URI baseUrl, String apiKey, Duration timeout, List<String> blockedProviders) {

    public InferenceProperties {
        blockedProviders = blockedProviders == null ? List.of() : List.copyOf(blockedProviders);
    }
}
