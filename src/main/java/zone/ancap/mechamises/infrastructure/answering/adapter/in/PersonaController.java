package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiReplyPrompts;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ReplyPrompt;

/** Lets the operator see and change who the bot is and which rules it follows when it writes. */
@Controller
class PersonaController {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    /**
     * One text box of the form, as the template needs it.
     *
     * @param original the text from the configuration, or null if it is still in force
     * @param lastChange null if there was none
     */
    public record Field(
            String name, String text, int mostCharacters, boolean valid, String original, String lastChange) {}

    private final JdbiReplyPrompts prompts;

    PersonaController(JdbiReplyPrompts prompts) {
        this.prompts = prompts;
    }

    @GetMapping("/persona")
    String show(Model model) {
        model.addAttribute("fields", fields(prompts.current()::get));
        return "persona";
    }

    @PostMapping("/persona")
    ModelAndView save(@RequestParam Map<String, String> form, Principal operator, RedirectAttributes redirect) {
        Function<ReplyPrompt, String> typed = prompt -> form.getOrDefault(prompt.name(), "");
        var texts = new EnumMap<ReplyPrompt, String>(ReplyPrompt.class);
        for (ReplyPrompt prompt : ReplyPrompt.values()) {
            ReplyPrompt.usable(typed.apply(prompt)).ifPresent(text -> texts.put(prompt, text));
        }
        if (texts.size() < ReplyPrompt.values().length) {
            return new ModelAndView("persona", Map.of("fields", fields(typed)), HttpStatus.BAD_REQUEST);
        }
        prompts.change(texts, new Operator(operator.getName()));
        redirect.addFlashAttribute("saved", true);
        return new ModelAndView("redirect:/persona");
    }

    private List<Field> fields(Function<ReplyPrompt, String> textOf) {
        return Arrays.stream(ReplyPrompt.values())
                .map(prompt -> toField(prompt, textOf.apply(prompt)))
                .toList();
    }

    private Field toField(ReplyPrompt prompt, String text) {
        String original = prompts.original(prompt);
        String lastChange = prompts.lastChange(prompt)
                .map(change -> change.by().name() + ", " + TIME.format(change.at()))
                .orElse(null);
        return new Field(
                prompt.name(),
                text,
                ReplyPrompt.mostCharacters(),
                ReplyPrompt.usable(text).isPresent(),
                original.equals(text) ? null : original,
                lastChange);
    }
}
