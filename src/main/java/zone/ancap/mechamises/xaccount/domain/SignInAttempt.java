package zone.ancap.mechamises.xaccount.domain;

import java.io.Serializable;
import java.net.URI;

/**
 * A sign-in that was started but not finished yet.
 *
 * @param url the page on X where the operator gives permission
 * @param state comes back from X unchanged, which proves that the answer belongs to this attempt
 * @param codeVerifier proves to X that whoever finishes the attempt also started it
 */
public record SignInAttempt(URI url, String state, String codeVerifier) implements Serializable {

    /** Keeps the secrets out of logs. */
    @Override
    public String toString() {
        return "SignInAttempt[]";
    }
}
