package zone.ancap.mechamises.infrastructure.knowledge.config;

import java.net.URI;
import java.time.Duration;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How to reach the wikis.
 *
 * @param maxPassages how many sections are read for one question
 * @param ignoredHeadings sections that never help to answer a question, such as bibliographies
 */
@ConfigurationProperties("mecha-mises.wiki")
public record WikiProperties(
        URI germanUrl, URI englishUrl, String apiKey, Duration timeout, int maxPassages, Set<String> ignoredHeadings) {}
