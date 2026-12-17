package zone.ancap.mechamises.application.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.admin.port.out.Accounts;
import zone.ancap.mechamises.domain.admin.Account;

class CreateFirstAccountTest {

    private static final String PASSWORD = "correct-horse-battery";

    private final FakeAccounts accounts = new FakeAccounts();
    private final CreateFirstAccount createFirstAccount =
            new CreateFirstAccount(accounts, password -> "hash of " + password);

    @Test
    void createsTheAccountAndStoresOnlyTheHash() {
        assertThat(createFirstAccount.create("admin", PASSWORD)).isTrue();

        assertThat(accounts.find("admin")).contains(new Account("admin", "hash of " + PASSWORD));
    }

    @Test
    void acceptsExactlyTwelveCharacters() {
        assertThat(createFirstAccount.create("admin", "twelve-chars")).isTrue();
        assertThat(accounts.find("admin")).contains(new Account("admin", "hash of twelve-chars"));
    }

    @Test
    void leavesExistingAccountsAlone() {
        accounts.save(new Account("someone", "their hash"));

        assertThat(createFirstAccount.create("admin", PASSWORD)).isFalse();

        assertThat(accounts.find("admin")).isEmpty();
    }

    @Test
    void refusesAShortPasswordBecauseTheLoginIsPublic() {
        assertThatThrownBy(() -> createFirstAccount.create("admin", "elevenchars"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The password needs at least 12 characters");
    }

    private static class FakeAccounts implements Accounts {

        private final Map<String, Account> byUsername = new HashMap<>();

        @Override
        public void save(Account account) {
            byUsername.put(account.username(), account);
        }

        @Override
        public Optional<Account> find(String username) {
            return Optional.ofNullable(byUsername.get(username));
        }

        @Override
        public boolean isEmpty() {
            return byUsername.isEmpty();
        }
    }
}
