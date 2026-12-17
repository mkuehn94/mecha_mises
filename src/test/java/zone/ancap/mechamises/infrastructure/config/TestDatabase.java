package zone.ancap.mechamises.infrastructure.config;

import org.flywaydb.core.Flyway;
import org.jdbi.v3.core.Jdbi;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/** An empty database in memory with the real schema. */
public final class TestDatabase {

    private TestDatabase() {}

    public static Jdbi create() {
        var dataSource = new SingleConnectionDataSource("jdbc:sqlite::memory:", true);
        Flyway.configure().dataSource(dataSource).load().migrate();
        return Jdbi.create(dataSource);
    }
}
