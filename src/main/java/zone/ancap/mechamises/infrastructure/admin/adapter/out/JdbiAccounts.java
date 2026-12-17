package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import java.util.Optional;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.admin.port.out.Accounts;
import zone.ancap.mechamises.domain.admin.Account;

/** Stores accounts in the database. */
public class JdbiAccounts implements Accounts {

    private final Jdbi jdbi;

    public JdbiAccounts(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    @Override
    public void save(Account account) {
        jdbi.useHandle(handle -> handle.createUpdate(
                        "INSERT OR REPLACE INTO account (username, password_hash) VALUES (:username, :hash)")
                .bind("username", account.username())
                .bind("hash", account.passwordHash())
                .execute());
    }

    @Override
    public Optional<Account> find(String username) {
        return jdbi.withHandle(handle -> handle.createQuery("SELECT * FROM account WHERE username = :username")
                .bind("username", username)
                .map((row, context) -> new Account(row.getString("username"), row.getString("password_hash")))
                .findOne());
    }

    @Override
    public boolean isEmpty() {
        return jdbi.withHandle(handle -> handle.createQuery("SELECT NOT EXISTS (SELECT 1 FROM account)")
                .mapTo(Boolean.class)
                .one());
    }
}
