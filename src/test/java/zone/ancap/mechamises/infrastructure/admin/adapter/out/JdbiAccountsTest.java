package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.admin.Account;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiAccountsTest {

    private final JdbiAccounts accounts = new JdbiAccounts(TestDatabase.create());

    @Test
    void remembersAccounts() {
        assertThat(accounts.isEmpty()).isTrue();

        accounts.save(new Account("admin", "some hash"));

        assertThat(accounts.isEmpty()).isFalse();
        assertThat(accounts.find("admin")).contains(new Account("admin", "some hash"));
        assertThat(accounts.find("nobody")).isEmpty();
    }
}
