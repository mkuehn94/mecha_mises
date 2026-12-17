package zone.ancap.mechamises.inference.adapter;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** How to reach the model service. Any service that speaks the OpenAI protocol will do. */
@ConfigurationProperties("mecha-mises.inference")
public record InferenceProperties(URI baseUrl, String apiKey, Duration timeout) {}
