package zone.ancap.mechamises.answering.adapter;

import java.util.List;
import java.util.Map;
import zone.ancap.mechamises.answering.application.Literature;
import zone.ancap.mechamises.answering.application.ServiceUnavailableException;
import zone.ancap.mechamises.answering.domain.Language;
import zone.ancap.mechamises.answering.domain.Source;
import zone.ancap.mechamises.knowledge.application.FindPassages;
import zone.ancap.mechamises.knowledge.application.WikiUnavailableException;
import zone.ancap.mechamises.knowledge.domain.Passage;

/** Finds sources in the wiki of the language the question was asked in. */
public class WikiLiterature implements Literature {

    private final Map<Language, FindPassages> wikis;

    public WikiLiterature(Map<Language, FindPassages> wikis) {
        this.wikis = Map.copyOf(wikis);
    }

    @Override
    public void checkAvailable() {
        wikis.forEach((language, wiki) -> {
            try {
                wiki.checkAvailable();
            } catch (WikiUnavailableException e) {
                throw unavailable(language, e);
            }
        });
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
