package zone.ancap.mechamises.infrastructure.xaccount.config;

import java.time.Clock;
import org.jdbi.v3.core.Jdbi;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.port.out.XSignIn;
import zone.ancap.mechamises.application.xaccount.service.ConnectAccount;
import zone.ancap.mechamises.application.xaccount.service.CurrentAccess;
import zone.ancap.mechamises.infrastructure.xaccount.adapter.out.JdbiConnections;
import zone.ancap.mechamises.infrastructure.xaccount.adapter.out.TokenCipher;
import zone.ancap.mechamises.infrastructure.xaccount.adapter.out.XdkSignIn;

/** Connects the account context to X and to the database. */
@Configuration
@EnableConfigurationProperties(XProperties.class)
public class XConfiguration {

    @Bean
    Connections connections(Jdbi jdbi, XProperties properties) {
        return new JdbiConnections(jdbi, new TokenCipher(properties.tokenEncryptionKey()));
    }

    @Bean
    XSignIn xSignIn(XProperties properties) {
        return new XdkSignIn(properties, Clock.systemUTC());
    }

    @Bean
    ConnectAccount connectAccount(XSignIn signIn, Connections connections) {
        return new ConnectAccount(signIn, connections, Clock.systemUTC());
    }

    @Bean
    CurrentAccess currentAccess(Connections connections, XSignIn signIn) {
        return new CurrentAccess(connections, signIn, Clock.systemUTC());
    }
}
