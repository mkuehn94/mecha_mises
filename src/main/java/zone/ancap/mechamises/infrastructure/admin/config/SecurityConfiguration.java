package zone.ancap.mechamises.infrastructure.admin.config;

import java.time.Clock;
import org.jdbi.v3.core.Jdbi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.savedrequest.DefaultSavedRequest;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import zone.ancap.mechamises.application.admin.port.out.Accounts;
import zone.ancap.mechamises.application.admin.service.LoginThrottle;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.infrastructure.admin.adapter.in.ApiAuthentication;
import zone.ancap.mechamises.infrastructure.admin.adapter.in.LoginThrottleFilter;
import zone.ancap.mechamises.infrastructure.admin.adapter.out.JdbiApiKeys;

/** Everything needs a login, except the login page itself and the health check. */
@Configuration
public class SecurityConfiguration {

    @Bean
    ManageKeys keys(Jdbi db) {
        return new ManageKeys(new JdbiApiKeys(db), Clock.systemUTC());
    }

    @Bean
    @Order(1)
    SecurityFilterChain apiSecurity(HttpSecurity http, ManageKeys keys) throws Exception {
        return http.securityMatcher("/api/**")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .requestCache(cache -> cache.disable())
                .exceptionHandling(errors -> errors.authenticationEntryPoint((req, res, problem) -> {
                            res.setHeader("WWW-Authenticate", "Bearer");
                            res.setStatus(401);
                        })
                        .accessDeniedHandler((req, res, problem) -> res.setStatus(403)))
                .addFilterBefore(new ApiAuthentication(keys), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(rules -> rules.requestMatchers("/api/v1/keys/**")
                        .hasAuthority("KEYS")
                        .requestMatchers(HttpMethod.GET, "/api/v1/**")
                        .hasAuthority("READ")
                        .requestMatchers("/api/v1/cases/policy")
                        .hasAuthority("CONFIGURE")
                        .requestMatchers("/api/v1/drafts/*/post")
                        .hasAuthority("PUBLISH")
                        .requestMatchers(
                                "/api/v1/mentions/*/reprocess",
                                "/api/v1/drafts/**",
                                "/api/v1/chat/**",
                                "/api/v1/cases/**")
                        .hasAuthority("REVIEW")
                        .requestMatchers(
                                "/api/v1/models/**",
                                "/api/v1/wikis/**",
                                "/api/v1/settings/**",
                                "/api/v1/persona/**",
                                "/api/v1/theme")
                        .hasAuthority("CONFIGURE")
                        .requestMatchers("/api/v1/x/**", "/api/v1/operations/**")
                        .hasAuthority("OPERATE")
                        .anyRequest()
                        .denyAll())
                .build();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, LoginThrottle throttle) throws Exception {
        return http.authorizeHttpRequests(
                        requests -> requests.requestMatchers("/login", "/mises.webp", "/style.css", "/actuator/health")
                                .permitAll()
                                .anyRequest()
                                .authenticated())
                .formLogin(form -> form.loginPage("/login")
                        .successHandler(clearing(throttle))
                        .permitAll())
                .addFilterBefore(new LoginThrottleFilter(throttle), UsernamePasswordAuthenticationFilter.class)
                .logout(logout -> logout.permitAll())
                .build();
    }

    @Bean
    LoginThrottle loginThrottle() {
        return new LoginThrottle(Clock.systemUTC());
    }

    /** Forgives earlier wrong passwords, then shows the page the operator wanted to see. */
    private static AuthenticationSuccessHandler clearing(LoginThrottle throttle) {
        var cache = new HttpSessionRequestCache();
        var showPage = new SavedRequestAwareAuthenticationSuccessHandler();
        showPage.setRequestCache(cache);
        return (request, response, login) -> {
            throttle.succeeded(LoginThrottleFilter.clientOf(request));
            // A new GET on the error page has no original error attributes and would show status 999.
            if (cache.getRequest(request, response) instanceof DefaultSavedRequest saved
                    && saved.getRequestURI().equals(request.getContextPath() + "/error")) {
                cache.removeRequest(request, response);
            }
            showPage.onAuthenticationSuccess(request, response, login);
        };
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(Accounts accounts) {
        return username -> accounts.find(username)
                .map(account -> User.withUsername(account.username())
                        .password(account.passwordHash())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("No such account"));
    }
}
