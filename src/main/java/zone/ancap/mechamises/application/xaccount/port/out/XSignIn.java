package zone.ancap.mechamises.application.xaccount.port.out;

import zone.ancap.mechamises.application.xaccount.service.XRefusedException;
import zone.ancap.mechamises.application.xaccount.service.XUnavailableException;
import zone.ancap.mechamises.domain.xaccount.SignInAttempt;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.domain.xaccount.XTokens;

/**
 * Port: the sign-in service of X.
 *
 * <p>Every method that asks X throws {@link XRefusedException} if X says no, and {@link XUnavailableException} if X
 * cannot be reached or is in trouble.
 */
public interface XSignIn {

    /** Prepares an attempt without asking X. */
    SignInAttempt begin();

    /** Exchanges the code X hands out after the operator gave permission. */
    XTokens redeem(String code, String codeVerifier);

    /** Exchanges a refresh token for new tokens. The old refresh token may stop working. */
    XTokens renew(String refreshToken);

    /** Asks which account the token belongs to. X charges for this. */
    XAccount accountOf(XTokens tokens);
}
