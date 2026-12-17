package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import zone.ancap.mechamises.application.admin.port.in.Themes;

@Component
class ThemeAdvice implements HandlerInterceptor, WebMvcConfigurer {
    private final Themes themes;

    ThemeAdvice(Themes themes) {
        this.themes = themes;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).excludePathPatterns("/api/**", "/error");
    }

    @Override
    public void postHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView view) {
        if (view == null || view.getViewName() == null || view.getViewName().startsWith("redirect:")) return;
        var user = request.getUserPrincipal();
        if (user != null)
            view.addObject("adminTheme", themes.current(user.getName()).name());
    }
}
