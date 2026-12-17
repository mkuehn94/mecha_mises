package zone.ancap.mechamises;

import javax.sql.DataSource;
import org.jdbi.v3.core.Jdbi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The one database all contexts share. Each context reads and writes only its own tables. */
@Configuration
class DatabaseConfiguration {

    @Bean
    Jdbi jdbi(DataSource dataSource) {
        return Jdbi.create(dataSource);
    }
}
