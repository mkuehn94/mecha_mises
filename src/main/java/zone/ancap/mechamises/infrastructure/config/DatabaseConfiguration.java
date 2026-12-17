package zone.ancap.mechamises.infrastructure.config;

import javax.sql.DataSource;
import org.jdbi.v3.core.Jdbi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The one database all contexts share. Each context reads and writes only its own tables. */
@Configuration
public class DatabaseConfiguration {

    @Bean
    @org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
    Jdbi jdbi(DataSource dataSource) {
        return Jdbi.create(dataSource);
    }
}
