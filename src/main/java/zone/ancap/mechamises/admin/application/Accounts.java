package zone.ancap.mechamises.admin.application;

import java.util.Optional;
import zone.ancap.mechamises.admin.domain.Account;

/** Port: stores accounts. */
public interface Accounts {

    void save(Account account);

    Optional<Account> find(String username);

    boolean isEmpty();
}
