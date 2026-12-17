package zone.ancap.mechamises.infrastructure.knowledge.config;

import java.net.URI;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.application.knowledge.service.FindPassages;
import zone.ancap.mechamises.infrastructure.knowledge.adapter.out.McpWiki;

/** Connects the knowledge context to one wiki per language. */
@Configuration
@EnableConfigurationProperties(WikiProperties.class)
public class WikiConfiguration {

    @Bean
    FindPassages germanPassages(WikiProperties properties) {
        return passagesFrom(properties.germanUrl(), properties);
    }

    @Bean
    FindPassages englishPassages(WikiProperties properties) {
        return passagesFrom(properties.englishUrl(), properties);
    }

    private static FindPassages passagesFrom(URI url, WikiProperties properties) {
        return new FindPassages(
                new McpWiki(url, properties.apiKey(), properties.timeout()),
                properties.maxPassages(),
                properties.ignoredHeadings());
    }
}
