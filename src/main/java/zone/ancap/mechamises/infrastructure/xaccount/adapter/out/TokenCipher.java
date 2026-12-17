package zone.ancap.mechamises.infrastructure.xaccount.adapter.out;

import org.springframework.security.crypto.encrypt.Encryptors;
import org.springframework.security.crypto.encrypt.TextEncryptor;

/** Encrypts tokens before they are stored, so that a copy of the database alone does not give access to the account. */
public class TokenCipher {

    /** Salts protect guessable passwords. The key is long and random, so a fixed salt is enough. */
    private static final String SALT = "6d656368616d6973";

    private final String key;

    public TokenCipher(String key) {
        this.key = key;
    }

    String encrypt(String token) {
        return encryptor().encrypt(token);
    }

    String decrypt(String encrypted) {
        return encryptor().decrypt(encrypted);
    }

    private TextEncryptor encryptor() {
        return Encryptors.delux(key, SALT);
    }
}
