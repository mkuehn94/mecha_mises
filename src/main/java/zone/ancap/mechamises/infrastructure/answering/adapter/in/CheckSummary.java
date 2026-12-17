package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import zone.ancap.mechamises.application.answering.port.out.ReplyChecks;

@ControllerAdvice(assignableTypes = ReviewController.class)
record CheckSummary(ReplyChecks checks) {
    @ModelAttribute
    void attachSettings(Model page, jakarta.servlet.http.HttpServletRequest request) {
        if ("/drafts".equals(request.getServletPath())
                || request.getRequestURI().endsWith("/drafts")) {
            page.addAttribute("checkPolicy", checks.current());
            page.addAttribute("pendingChecks", checks.pending());
        }
    }
}
