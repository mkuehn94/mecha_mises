package zone.ancap.mechamises.infrastructure.admin.config;

import org.jdbi.v3.core.Jdbi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import zone.ancap.mechamises.application.admin.port.out.Accounts;
import zone.ancap.mechamises.application.admin.service.CreateFirstAccount;
import zone.ancap.mechamises.infrastructure.admin.adapter.out.JdbiAccounts;

/** Sets up the accounts, including the first one. */
@Configuration
@EnableConfigurationProperties(AdminProperties.class)
public class AccountConfiguration {

    private static final Logger log = LoggerFactory.getLogger(AccountConfiguration.class);

    @Bean
    Accounts accounts(Jdbi jdbi) {
        return new JdbiAccounts(jdbi);
    }

    @Bean
    ApplicationRunner firstAccount(Accounts accounts, PasswordEncoder encoder, AdminProperties properties) {
        return arguments -> {
            if (properties.password().isEmpty()) {
                if (accounts.isEmpty()) {
                    log.warn("Nobody can log in: there is no account yet, and ADMIN_PASSWORD is not set");
                }
                return;
            }
            var createFirstAccount = new CreateFirstAccount(accounts, encoder::encode);
            if (createFirstAccount.create(properties.username(), properties.password())) {
                log.info("Created the first account: {}", properties.username());
            }
        };
    }
}
