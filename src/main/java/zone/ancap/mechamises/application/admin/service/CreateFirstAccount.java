package zone.ancap.mechamises.application.admin.service;

import zone.ancap.mechamises.application.admin.port.out.Accounts;
import zone.ancap.mechamises.application.admin.port.out.PasswordHasher;
import zone.ancap.mechamises.domain.admin.Account;

/** Use case: gives a new installation its first account. */
public class CreateFirstAccount {

    private static final int MIN_PASSWORD_LENGTH = 12;

    private final Accounts accounts;
    private final PasswordHasher hasher;

    public CreateFirstAccount(Accounts accounts, PasswordHasher hasher) {
        this.accounts = accounts;
        this.hasher = hasher;
    }

    /** Creates the account unless there already is one, and tells whether it did. */
    public boolean create(String username, String password) {
        if (!accounts.isEmpty()) {
            return false;
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("The password needs at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        accounts.save(new Account(username, hasher.hash(password)));
        return true;
    }
}
