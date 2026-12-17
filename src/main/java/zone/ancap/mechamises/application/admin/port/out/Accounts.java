package zone.ancap.mechamises.application.admin.port.out;

import java.util.Optional;
import zone.ancap.mechamises.domain.admin.Account;

/** Port: stores accounts. */
public interface Accounts {

    void save(Account account);

    Optional<Account> find(String username);

    boolean isEmpty();
}
