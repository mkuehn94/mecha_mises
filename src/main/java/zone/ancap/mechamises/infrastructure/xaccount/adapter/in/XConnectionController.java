package zone.ancap.mechamises.infrastructure.xaccount.adapter.in;

import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.view.RedirectView;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.service.ConnectAccount;
import zone.ancap.mechamises.application.xaccount.service.XRefusedException;
import zone.ancap.mechamises.application.xaccount.service.XUnavailableException;
import zone.ancap.mechamises.domain.xaccount.SignInAttempt;
import zone.ancap.mechamises.domain.xaccount.XAccount;

/** Leads the operator to X to give permission, and receives them when they come back. */
@Controller
class XConnectionController {

    private static final Logger log = LoggerFactory.getLogger(XConnectionController.class);

    private static final String ATTEMPT = "xSignInAttempt";

    private final ConnectAccount connectAccount;
    private final Connections connections;

    XConnectionController(ConnectAccount connectAccount, Connections connections) {
        this.connectAccount = connectAccount;
        this.connections = connections;
    }

    @PostMapping("/x/connect")
    RedirectView connect(HttpSession session) {
        SignInAttempt attempt = connectAccount.begin();
        session.setAttribute(ATTEMPT, attempt);
        var redirect = new RedirectView(attempt.url().toString());
        redirect.setExpandUriTemplateVariables(false);
        return redirect;
    }

    @GetMapping("/x/callback")
    String callback(
            @RequestParam(defaultValue = "") String code,
            @RequestParam(defaultValue = "") String state,
            HttpSession session,
            Principal operator,
            RedirectAttributes redirect) {
        SignInAttempt attempt = (SignInAttempt) session.getAttribute(ATTEMPT);
        session.removeAttribute(ATTEMPT);
        redirect.addFlashAttribute("xResult", finish(attempt, state, code, operator));
        return "redirect:/";
    }

    @PostMapping("/x/disconnect")
    String disconnect(Principal operator) {
        connections.disconnect();
        log.info("{} disconnected the X account", operator.getName());
        return "redirect:/";
    }

    /** Returns the last part of the key of the message that tells the operator how it went. */
    private String finish(SignInAttempt attempt, String state, String code, Principal operator) {
        if (attempt == null || !attempt.state().equals(state)) {
            return "expired";
        }
        if (code.isEmpty()) {
            return "denied";
        }
        try {
            XAccount account = connectAccount.finish(attempt, code);
            log.info("{} connected the X account @{} ({})", operator.getName(), account.username(), account.id());
            return "connected";
        } catch (XRefusedException e) {
            log.error("X refused the sign-in", e);
            return "refused";
        } catch (XUnavailableException e) {
            log.error("X was unavailable during the sign-in", e);
            return "unavailable";
        }
    }
}
