package zone.ancap.mechamises.answering.adapter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/** The models and prompts to start with, until the operator changes them. */
@ConfigurationProperties("mecha-mises.models")
record ModelProperties(Job classification, Job searchTerms, Job reply) {

    record Job(String model, Resource prompt) {

        private ModelSettings.Job toSettings() {
            try {
                return new ModelSettings.Job(model, prompt.getContentAsString(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot read the prompt " + prompt, e);
            }
        }
    }

    ModelSettings toSettings() {
        return new ModelSettings(classification.toSettings(), searchTerms.toSettings(), reply.toSettings());
    }
}
