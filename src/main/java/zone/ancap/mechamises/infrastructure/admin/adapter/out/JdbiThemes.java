package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.admin.port.in.Themes;

@Component
class JdbiThemes implements Themes {
    private final Jdbi jdbi;

    JdbiThemes(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    @Override
    public Theme current(String username) {
        return jdbi.withHandle(h -> h.createQuery("SELECT theme FROM admin_theme WHERE username = :user")
                .bind("user", username)
                .mapTo(String.class)
                .findOne()
                .map(Theme::valueOf)
                .orElse(Theme.system));
    }

    @Override
    public void save(String username, Theme theme) {
        jdbi.useHandle(h -> h.createUpdate("""
            INSERT INTO admin_theme(username, theme) VALUES (:user, :theme)
            ON CONFLICT(username) DO UPDATE SET theme=excluded.theme
            """)
                .bind("user", username)
                .bind("theme", theme.name())
                .execute());
    }
}
