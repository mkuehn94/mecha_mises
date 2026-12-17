package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.domain.admin.ApiKey;

public final class ApiAuthentication extends OncePerRequestFilter {
    private final ManageKeys keys;

    public ApiAuthentication(ManageKeys keys) {
        this.keys = keys;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            keys.authenticate(header.substring(7)).ifPresent(ApiAuthentication::authenticate);
        }
        chain.doFilter(request, response);
    }

    private static void authenticate(ApiKey key) {
        var authorities = key.permissions().stream()
                .map(p -> new SimpleGrantedAuthority(p.name()))
                .toList();
        var auth = UsernamePasswordAuthenticationToken.authenticated(key.actorName(), null, authorities);
        auth.setDetails(key);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
