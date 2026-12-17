package zone.ancap.mechamises.infrastructure.audit.config;

import org.jdbi.v3.core.Jdbi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.infrastructure.audit.adapter.out.JdbiExpenses;

/** Connects the audit context to the database. */
@Configuration
public class AuditConfiguration {

    @Bean
    Expenses expenses(Jdbi jdbi) {
        return new JdbiExpenses(jdbi);
    }
}
