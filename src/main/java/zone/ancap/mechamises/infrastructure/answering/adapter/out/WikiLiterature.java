package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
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
    public EnumSet<Language> checkAvailable() {
        var available = EnumSet.noneOf(Language.class);
        for (var entry : wikis.entrySet()) {
            try {
                entry.getValue().checkAvailable();
                available.add(entry.getKey());
            } catch (WikiUnavailableException unavailable) {
                if (wikis.size() == 1) throw new Outage(entry.getKey(), unavailable);
            }
        }
        if (available.isEmpty()) throw new ServiceUnavailableException("all wikis", null);
        return available;
    }

    @Override
    public List<Source> find(String searchTerms, Language language) {
        try {
            return wikis.get(language).matching(searchTerms).stream()
                    .map(WikiLiterature::toSource)
                    .toList();
        } catch (WikiUnavailableException e) {
            throw new Outage(language, e);
        }
    }

    private static Source toSource(Passage passage) {
        String title =
                passage.heading().isEmpty() ? passage.pageTitle() : passage.pageTitle() + ": " + passage.heading();
        return new Source(title, passage.text());
    }
}
