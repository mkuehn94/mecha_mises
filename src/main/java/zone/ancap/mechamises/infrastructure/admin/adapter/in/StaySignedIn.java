package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.RememberMeAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;
import zone.ancap.mechamises.infrastructure.admin.adapter.out.JdbiRememberedLogins;

/**
 * Keeps the operator signed in across restarts and closed browsers, for a week after the last use.
 *
 * <p>As a filter it sees every request, also those that still have a session, and starts the week anew. Signing in
 * without a session then only needs the name the filter found.
 */
public class StaySignedIn extends OncePerRequestFilter implements RememberMeServices, LogoutHandler {

    static final String COOKIE = "mecha_login";

    private static final String USER = StaySignedIn.class.getName() + ".user";

    private final JdbiRememberedLogins logins;
    private final UserDetailsService users;
    private final String key;

    /**
     * @param key proves to the authentication provider that the login comes from here
     */
    public StaySignedIn(JdbiRememberedLogins logins, UserDetailsService users, String key) {
        this.logins = logins;
        this.users = users;
        this.key = key;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        tokenOf(request).ifPresent(token -> renew(token, request, response));
        chain.doFilter(request, response);
    }

    private void renew(String token, HttpServletRequest request, HttpServletResponse response) {
        var renewal = logins.renew(token);
        if (renewal.isEmpty()) {
            send("", Duration.ZERO, request, response);
            return;
        }
        request.setAttribute(USER, renewal.get().username());
        if (renewal.get().extended()) {
            send(token, JdbiRememberedLogins.LIFETIME, request, response);
        }
    }

    @Override
    public Authentication autoLogin(HttpServletRequest request, HttpServletResponse response) {
        if (!(request.getAttribute(USER) instanceof String username)) {
            return null;
        }
        try {
            UserDetails user = users.loadUserByUsername(username);
            return new RememberMeAuthenticationToken(key, user, user.getAuthorities());
        } catch (UsernameNotFoundException gone) {
            return null;
        }
    }

    /** A wrong password proves nothing about the browser that is already signed in. */
    @Override
    public void loginFail(HttpServletRequest request, HttpServletResponse response) {}

    @Override
    public void loginSuccess(HttpServletRequest request, HttpServletResponse response, Authentication login) {
        tokenOf(request).ifPresent(logins::revoke);
        send(logins.issue(login.getName()), JdbiRememberedLogins.LIFETIME, request, response);
    }

    @Override
    public void logout(HttpServletRequest request, HttpServletResponse response, Authentication login) {
        tokenOf(request).ifPresent(logins::revoke);
        send("", Duration.ZERO, request, response);
    }

    private static Optional<String> tokenOf(HttpServletRequest request) {
        return Optional.ofNullable(WebUtils.getCookie(request, COOKIE))
                .map(Cookie::getValue)
                .filter(value -> !value.isBlank());
    }

    private static void send(
            String token, Duration lifetime, HttpServletRequest request, HttpServletResponse response) {
        String path = request.getContextPath().isEmpty() ? "/" : request.getContextPath();
        ResponseCookie cookie = ResponseCookie.from(COOKIE, token)
                .path(path)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .maxAge(lifetime)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
