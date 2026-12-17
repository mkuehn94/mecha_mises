package zone.ancap.mechamises.infrastructure.answering.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ModelSettings;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ReplyPrompt;

/** The models and prompts to start with, until the operator changes them. */
@ConfigurationProperties("mecha-mises.models")
public record ModelProperties(Job classification, Job searchTerms, Reply reply) {

    record Job(String model, Resource prompt) {

        private ModelSettings.Job toSettings() {
            return new ModelSettings.Job(model, textOf(prompt));
        }
    }

    record Reply(String model, Resource persona, Resource rules) {}

    Map<ReplyPrompt, String> replyPrompts() {
        return Map.of(ReplyPrompt.PERSONA, textOf(reply.persona()), ReplyPrompt.RULES, textOf(reply.rules()));
    }

    public ModelSettings toSettings() {
        return toSettings(replyPrompts());
    }

    ModelSettings toSettings(Map<ReplyPrompt, String> replyPrompts) {
        return new ModelSettings(
                classification.toSettings(),
                searchTerms.toSettings(),
                new ModelSettings.Job(reply.model(), ReplyPrompt.joined(replyPrompts)));
    }

    private static String textOf(Resource prompt) {
        try {
            return prompt.getContentAsString(StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the prompt " + prompt, e);
        }
    }
}
