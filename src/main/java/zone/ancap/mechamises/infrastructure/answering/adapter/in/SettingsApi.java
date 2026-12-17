package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.answering.service.AnsweringSetting;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiAnsweringSettings;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiReplyPrompts;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ReplyPrompt;

@RestController
@RequestMapping("/api/v1")
class SettingsApi {
    private final JdbiAnsweringSettings settings;
    private final JdbiReplyPrompts prompts;

    SettingsApi(JdbiAnsweringSettings settings, JdbiReplyPrompts prompts) {
        this.settings = settings;
        this.prompts = prompts;
    }

    @GetMapping("/settings")
    Map<AnsweringSetting, Integer> settings() {
        return settings.values();
    }

    @PostMapping("/settings")
    Map<AnsweringSetting, Integer> change(@RequestBody Map<AnsweringSetting, Integer> changes, Principal principal) {
        changes.forEach((setting, value) -> {
            if (value == null || !setting.accepts(value)) throw invalid();
        });
        settings.change(changes, new Operator(principal.getName()));
        return settings();
    }

    @GetMapping("/persona")
    Map<ReplyPrompt, String> persona() {
        return prompts.current();
    }

    @PostMapping("/persona")
    Map<ReplyPrompt, String> update(@RequestBody Map<ReplyPrompt, String> changes, Principal principal) {
        var cleaned = new EnumMap<ReplyPrompt, String>(ReplyPrompt.class);
        changes.forEach((prompt, text) -> {
            if (text == null) throw invalid();
            cleaned.put(prompt, ReplyPrompt.usable(text).orElseThrow(SettingsApi::invalid));
        });
        prompts.change(cleaned, new Operator(principal.getName()));
        return persona();
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
}
