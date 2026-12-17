package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Set;
import org.jdbi.v3.core.Jdbi;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Only record the route template, never query strings, path values, headers or submitted data. */
@Component
public record ActionLog(Jdbi db) implements HandlerInterceptor, WebMvcConfigurer {
    private static final String ATTRIBUTE = ActionLog.class.getName();
    private static final Set<String> WRITES = Set.of("PUT", "POST", "DELETE", "PATCH");

    public record Action(long id, long started, String actor, String method, String route, Integer status) {}

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).excludePathPatterns("/error");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var actor = request.getUserPrincipal();
        var pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (actor == null || pattern == null || !WRITES.contains(request.getMethod())) return true;
        long id = db.withHandle(h -> h.createQuery("""
            INSERT INTO admin_action(started_at,actor,method,route) VALUES (?,?,?,?) RETURNING id
            """)
                .bind(0, System.currentTimeMillis())
                .bind(1, actor.getName())
                .bind(2, request.getMethod())
                .bind(3, pattern.toString())
                .mapTo(Long.class)
                .one());
        request.setAttribute(ATTRIBUTE, id);
        return true;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request, HttpServletResponse response, Object handler, Exception failure) {
        if (request.getAttribute(ATTRIBUTE) instanceof Long id)
            db.useHandle(h -> h.execute(
                    "UPDATE admin_action SET http_status=? WHERE id=?",
                    failure == null ? response.getStatus() : 500,
                    id));
    }

    public List<Action> recent(int page) {
        return db.withHandle(h -> h.createQuery("SELECT * FROM admin_action ORDER BY id DESC LIMIT 50 OFFSET ?")
                .bind(0, Math.max(0, page - 1L) * 50)
                .map((r, c) -> new Action(
                        r.getLong("id"),
                        r.getLong("started_at"),
                        r.getString("actor"),
                        r.getString("method"),
                        r.getString("route"),
                        r.getObject("http_status", Integer.class)))
                .list());
    }
}
