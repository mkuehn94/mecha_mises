package zone.ancap.mechamises.infrastructure.knowledge.config;

import org.jdbi.v3.core.Jdbi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.application.knowledge.service.FindPassages;
import zone.ancap.mechamises.domain.knowledge.WikiServer.Language;
import zone.ancap.mechamises.infrastructure.knowledge.adapter.out.*;

@Configuration
@EnableConfigurationProperties(WikiProperties.class)
public class WikiConfiguration {
    @Bean
    JdbiWikiServers wikiServers(
            Jdbi db, WikiProperties properties, @Value("${mecha-mises.x.token-encryption-key:}") String key) {
        return new JdbiWikiServers(db, properties, key);
    }

    @Bean
    WikiCallLog wikiLog(Jdbi db) {
        return new WikiCallLog(db);
    }

    @Bean
    FindPassages germanPassages(JdbiWikiServers servers, WikiCallLog log) {
        return new FindPassages(() -> RecordedWiki.select(servers.active(Language.DE), log));
    }

    @Bean
    FindPassages englishPassages(JdbiWikiServers servers, WikiCallLog log) {
        return new FindPassages(() -> RecordedWiki.select(servers.active(Language.EN), log));
    }
}
