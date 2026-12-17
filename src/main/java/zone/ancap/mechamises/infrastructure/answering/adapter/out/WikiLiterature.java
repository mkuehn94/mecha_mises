package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.knowledge.service.FindPassages;
import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.domain.knowledge.Passage;

/** Finds sources in the wiki of the language the question was asked in. */
public class WikiLiterature implements Literature {

    private final Map<Language, FindPassages> wikis;

    public WikiLiterature(Map<Language, FindPassages> wikis) {
        this.wikis = Map.copyOf(wikis);
    }

    @Override
    public void checkAvailable() {
        var failures = wikis.entrySet().stream()
                .map(entry -> check(entry.getKey(), entry.getValue()))
                .flatMap(Optional::stream)
                .toList();
        if (!failures.isEmpty() && failures.size() == wikis.size()) throw failures.getFirst();
    }

    private static Optional<ServiceUnavailableException> check(Language language, FindPassages wiki) {
        try {
            wiki.checkAvailable();
            return Optional.empty();
        } catch (WikiUnavailableException e) {
            return Optional.of(unavailable(language, e));
        }
    }

    @Override
    public List<Source> find(String searchTerms, Language language) {
        try {
            return wikis.get(language).matching(searchTerms).stream()
                    .map(WikiLiterature::toSource)
                    .toList();
        } catch (WikiUnavailableException e) {
            throw unavailable(language, e);
        }
    }

    private static ServiceUnavailableException unavailable(Language language, WikiUnavailableException cause) {
        return new ServiceUnavailableException("wiki (" + language + ")", cause);
    }

    private static Source toSource(Passage passage) {
        String title =
                passage.heading().isEmpty() ? passage.pageTitle() : passage.pageTitle() + ": " + passage.heading();
        return new Source(title, passage.text());
    }
}
