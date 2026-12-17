package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import zone.ancap.mechamises.application.answering.service.AnsweringSetting;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiAnsweringSettings;

/** Lets the operator see and change how the bot answers. */
@Controller
class AnsweringSettingsController {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    /** One line of the form, as the template needs it. The change is null if there was none. */
    public record Field(String name, String value, int smallest, int largest, boolean valid, String lastChange) {}

    private final JdbiAnsweringSettings settings;

    AnsweringSettingsController(JdbiAnsweringSettings settings) {
        this.settings = settings;
    }

    @GetMapping("/settings")
    String show(Model model) {
        Map<AnsweringSetting, Integer> values = settings.values();
        model.addAttribute("fields", fields(setting -> String.valueOf(values.get(setting))));
        return "settings";
    }

    @PostMapping("/settings")
    ModelAndView save(@RequestParam Map<String, String> form, Principal operator, RedirectAttributes redirect) {
        var values = new EnumMap<AnsweringSetting, Integer>(AnsweringSetting.class);
        for (AnsweringSetting setting : AnsweringSetting.values()) {
            parse(setting, form.get(setting.name())).ifPresent(value -> values.put(setting, value));
        }
        if (values.size() < AnsweringSetting.values().length) {
            var rejected = fields(setting -> form.getOrDefault(setting.name(), ""));
            return new ModelAndView("settings", Map.of("fields", rejected), HttpStatus.BAD_REQUEST);
        }
        settings.change(values, new Operator(operator.getName()));
        redirect.addFlashAttribute("saved", true);
        return new ModelAndView("redirect:/settings");
    }

    private List<Field> fields(Function<AnsweringSetting, String> valueOf) {
        return Arrays.stream(AnsweringSetting.values())
                .map(setting -> toField(setting, valueOf.apply(setting)))
                .toList();
    }

    private Field toField(AnsweringSetting setting, String value) {
        String lastChange = settings.lastChange(setting)
                .map(change -> change.by().name() + ", " + TIME.format(change.at()))
                .orElse(null);
        boolean valid = parse(setting, value).isPresent();
        return new Field(setting.name(), value, setting.smallest(), setting.largest(), valid, lastChange);
    }

    private static Optional<Integer> parse(AnsweringSetting setting, String text) {
        try {
            return Optional.of(Integer.valueOf(text)).filter(setting::accepts);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
