package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import org.springframework.web.filter.OncePerRequestFilter;
import zone.ancap.mechamises.application.admin.service.LoginThrottle;

/** Turns login tries away that come too soon, before the password is even looked at. */
public class LoginThrottleFilter extends OncePerRequestFilter {

    /** An IPv6 customer usually gets a whole network, whose addresses share their first four groups. */
    private static final int IPV6_NETWORK_GROUPS = 4;

    private final LoginThrottle throttle;

    public LoginThrottleFilter(LoginThrottle throttle) {
        this.throttle = throttle;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean isLogin = request.getMethod().equals("POST")
                && request.getRequestURI().equals(request.getContextPath() + "/login");
        if (isLogin && !throttle.admit(clientOf(request))) {
            response.sendRedirect(request.getContextPath() + "/login?wait");
            return;
        }
        chain.doFilter(request, response);
    }

    public static String clientOf(HttpServletRequest request) {
        String address = request.getRemoteAddr();
        String[] groups = address.split(":", IPV6_NETWORK_GROUPS + 1);
        return groups.length > IPV6_NETWORK_GROUPS
                ? String.join(":", Arrays.copyOf(groups, IPV6_NETWORK_GROUPS))
                : address;
    }
}
