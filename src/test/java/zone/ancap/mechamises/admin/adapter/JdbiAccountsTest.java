package zone.ancap.mechamises.admin.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.TestDatabase;
import zone.ancap.mechamises.admin.domain.Account;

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
