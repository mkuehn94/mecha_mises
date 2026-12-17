package zone.ancap.mechamises.knowledge.adapter;

import java.net.URI;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.knowledge.application.FindPassages;

/** Connects the knowledge context to one wiki per language. */
@Configuration
@EnableConfigurationProperties(WikiProperties.class)
class WikiConfiguration {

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
