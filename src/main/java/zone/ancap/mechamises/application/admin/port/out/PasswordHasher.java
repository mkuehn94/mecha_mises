package zone.ancap.mechamises.application.admin.port.out;

/** Port: turns a password into a hash from which it cannot be recovered. */
public interface PasswordHasher {

    String hash(String password);
}
