package zone.ancap.mechamises.xaccount.domain;

import java.util.Objects;

/** An account on X. The id never changes; the username can. */
public record XAccount(String id, String username) {

    public XAccount {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(username, "username");
    }
}
