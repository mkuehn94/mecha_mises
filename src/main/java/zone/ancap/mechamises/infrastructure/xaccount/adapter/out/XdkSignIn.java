package zone.ancap.mechamises.infrastructure.xaccount.adapter.out;

import com.x.xdk.XApiException;
import com.x.xdk.XClient;
import com.x.xdk.auth.OAuth2Pkce;
import com.x.xdk.auth.OAuth2Token;
import com.x.xdk.http.JdkHttpTransport;
import com.x.xdk.models.Schemas;
import java.net.URI;
import java.time.Clock;
import java.util.List;
import java.util.function.Supplier;
import zone.ancap.mechamises.application.xaccount.port.out.XSignIn;
import zone.ancap.mechamises.application.xaccount.service.XRefusedException;
import zone.ancap.mechamises.application.xaccount.service.XUnavailableException;
import zone.ancap.mechamises.domain.xaccount.SignInAttempt;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.domain.xaccount.XTokens;
import zone.ancap.mechamises.infrastructure.xaccount.config.XProperties;

/** Signs in with X's official Java SDK. */
public class XdkSignIn implements XSignIn {

    private static final String SIGN_IN_URL = "https://x.com/i";

    /** {@code offline.access} is what makes X hand out a refresh token. */
    private static final List<String> PERMISSIONS =
            List.of("tweet.read", "tweet.write", "users.read", "offline.access");

    private static final int SECRET_LENGTH = 64;
    private static final int TOO_MANY_REQUESTS = 429;

    private final XProperties properties;
    private final Clock clock;

    public XdkSignIn(XProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public SignInAttempt begin() {
        String state = OAuth2Pkce.generateCodeVerifier(SECRET_LENGTH);
        String codeVerifier = OAuth2Pkce.generateCodeVerifier(SECRET_LENGTH);
        OAuth2Pkce oauth = oauth();
        oauth.setPkceParameters(codeVerifier, null);
        return new SignInAttempt(URI.create(oauth.getAuthorizationUrl(state)), state, codeVerifier);
    }

    @Override
    public XTokens redeem(String code, String codeVerifier) {
        OAuth2Token token = ask(() -> oauth().exchangeCode(code, codeVerifier));
        return toTokens(token, token.getRefreshToken());
    }

    @Override
    public XTokens renew(String refreshToken) {
        OAuth2Token token = ask(() -> oauth().refreshToken(refreshToken));
        return toTokens(token, token.getRefreshToken() == null ? refreshToken : token.getRefreshToken());
    }

    @Override
    public XAccount accountOf(XTokens tokens) {
        try (XClient client = XClient.builder()
                .baseUrl(properties.apiUrl().toString())
                .accessToken(tokens.accessToken())
                .retry(false)
                .build()) {
            Schemas.User user = ask(() -> client.users().getMe()).getData();
            return new XAccount(user.getId(), user.getUsername());
        }
    }

    private OAuth2Pkce oauth() {
        return new OAuth2Pkce(
                properties.clientId(),
                properties.clientSecret(),
                properties.callbackUrl().toString(),
                PERMISSIONS,
                properties.apiUrl().toString(),
                SIGN_IN_URL,
                new JdkHttpTransport());
    }

    private XTokens toTokens(OAuth2Token token, String refreshToken) {
        return new XTokens(token.getAccessToken(), refreshToken, clock.instant().plusSeconds(token.getExpiresIn()));
    }

    private static <T> T ask(Supplier<T> request) {
        try {
            return request.get();
        } catch (XApiException e) {
            int status = e.getStatusCode();
            if (status >= 400 && status < 500 && status != TOO_MANY_REQUESTS) {
                throw new XRefusedException("X refused the request with status " + status, e);
            }
            throw new XUnavailableException("X did not answer properly (status " + status + ")", e);
        }
    }
}
