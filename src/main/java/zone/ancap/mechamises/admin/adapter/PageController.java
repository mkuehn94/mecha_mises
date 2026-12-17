package zone.ancap.mechamises.admin.adapter;

import java.security.Principal;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import zone.ancap.mechamises.xaccount.adapter.XProperties;
import zone.ancap.mechamises.xaccount.application.Connections;

/** Serves the pages that only show something. */
@Controller
class PageController {

    private final Connections connections;
    private final XProperties xProperties;

    PageController(Connections connections, XProperties xProperties) {
        this.connections = connections;
        this.xProperties = xProperties;
    }

    @GetMapping("/login")
    String login(@RequestParam Map<String, String> parameters, Model model) {
        model.addAttribute("failed", parameters.containsKey("error"));
        model.addAttribute("loggedOut", parameters.containsKey("logout"));
        return "login";
    }

    @GetMapping("/")
    String home(Principal principal, Model model) {
        model.addAttribute("username", principal.getName());
        model.addAttribute("xConfigured", xProperties.isComplete());
        connections.account().ifPresent(account -> model.addAttribute("xUsername", account.username()));
        return "home";
    }
}
