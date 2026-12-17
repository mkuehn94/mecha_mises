package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.util.List;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Question;
import zone.ancap.mechamises.domain.answering.Source;

/**
 * Writes down a question and its sources for a model.
 *
 * <p>Text by strangers goes between tags. Angle brackets in it are replaced, so nobody can close a tag early and pass
 * off their own words as ours.
 */
public final class ModelInput {

    /** Models can judge words but not characters. German needs about seven characters per word, plus some room. */
    private static final int CHARACTERS_PER_WORD = 8;

    private final StringBuilder text = new StringBuilder();

    private ModelInput() {}

    static ModelInput about(Question question) {
        ModelInput input = new ModelInput();
        question.context().ifPresent(context -> input.add("parent_post", context.value()));
        return input.add("post", question.text().value());
    }

    public ModelInput withLanguage(Language language) {
        return add("language", language == Language.GERMAN ? "German" : "English");
    }

    public ModelInput withSources(List<Source> sources) {
        sources.forEach(source -> add("source", source.title() + "\n" + source.passage()));
        return this;
    }

    public ModelInput withMaxLength(int characters) {
        return add("max_words", String.valueOf(characters / CHARACTERS_PER_WORD));
    }

    public ModelInput withRejectedReply(String rejectedText, String problem) {
        return add("rejected_reply", rejectedText).add("problem", problem);
    }

    private ModelInput add(String tag, String content) {
        String harmless = content.replace('<', '‹').replace('>', '›');
        text.append("<%s>\n%s\n</%s>\n".formatted(tag, harmless, tag));
        return this;
    }

    @Override
    public String toString() {
        return text.toString();
    }
}
