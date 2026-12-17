package zone.ancap.mechamises.admin.domain;

import java.util.Objects;

/** Lets one person log in. Only a hash of the password is kept. */
public record Account(String username, String passwordHash) {

    public Account {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("An account needs a username");
        }
        Objects.requireNonNull(passwordHash, "passwordHash");
    }

    /** Keeps the hash out of logs. */
    @Override
    public String toString() {
        return "Account[" + username + "]";
    }
}
