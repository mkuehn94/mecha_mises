package zone.ancap.mechamises.application.admin.port.in;

public interface Themes {
    enum Theme {
        system,
        day,
        night
    }

    Theme current(String username);

    void save(String username, Theme theme);
}
