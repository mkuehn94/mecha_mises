package zone.ancap.mechamises.admin.adapter;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The login of the first account, used only while there is no account yet. */
@ConfigurationProperties("mecha-mises.admin")
record AdminProperties(String username, String password) {}
