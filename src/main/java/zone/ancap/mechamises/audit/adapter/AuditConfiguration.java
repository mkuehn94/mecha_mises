package zone.ancap.mechamises.audit.adapter;

import org.jdbi.v3.core.Jdbi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.audit.application.Expenses;

/** Connects the audit context to the database. */
@Configuration
class AuditConfiguration {

    @Bean
    Expenses expenses(Jdbi jdbi) {
        return new JdbiExpenses(jdbi);
    }
}
