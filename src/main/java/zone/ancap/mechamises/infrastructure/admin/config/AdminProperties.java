package zone.ancap.mechamises.infrastructure.admin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The login of the first account, used only while there is no account yet. */
@ConfigurationProperties("mecha-mises.admin")
public record AdminProperties(String username, String password) {}
