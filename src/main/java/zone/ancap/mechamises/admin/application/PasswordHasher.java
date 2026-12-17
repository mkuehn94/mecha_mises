package zone.ancap.mechamises.admin.application;

/** Port: turns a password into a hash from which it cannot be recovered. */
public interface PasswordHasher {

    String hash(String password);
}
