package zone.ancap.mechamises.application.knowledge.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import zone.ancap.mechamises.application.knowledge.port.out.Wiki;
import zone.ancap.mechamises.domain.knowledge.Passage;
import zone.ancap.mechamises.domain.knowledge.SearchHit;
import zone.ancap.mechamises.domain.knowledge.WikiPage;

/** Use case: finds the passages of one wiki that best match some search terms, and reads them in full. */
public class FindPassages {

    /** Some hits are ignored, so more are requested than needed. */
    private static final int HITS_PER_PASSAGE = 4;

    public record Selection(Wiki wiki, int maxPassages, Set<String> ignoredHeadings) {}

    private final Supplier<Selection> current;

    public FindPassages(Wiki wiki, int maxPassages, Set<String> ignoredHeadings) {
        this(() -> new Selection(wiki, maxPassages, Set.copyOf(ignoredHeadings)));
    }

    public FindPassages(Supplier<Selection> current) {
        this.current = current;
    }

    /**
     * Returns the passages, best match first.
     *
     * @throws WikiUnavailableException if the wiki does not answer properly
     */
    public List<Passage> matching(String searchTerms) {
        var selection = current.get();
        var wiki = selection.wiki();
        int maxPassages = selection.maxPassages();
        Map<String, WikiPage> pagesByPath = new HashMap<>();
        return wiki.search(searchTerms, maxPassages * HITS_PER_PASSAGE).stream()
                .filter(hit -> !selection.ignoredHeadings().contains(hit.heading()))
                .limit(maxPassages)
                .map(hit -> passageBehind(hit, pagesByPath.computeIfAbsent(hit.path(), wiki::page)))
                .toList();
    }

    /**
     * Makes sure that the wiki answers.
     *
     * @throws WikiUnavailableException if it does not
     */
    public void checkAvailable() {
        current.get().wiki().checkAvailable();
    }

    private static Passage passageBehind(SearchHit hit, WikiPage page) {
        String text = page.section(hit.isIntroduction() ? hit.pageTitle() : hit.heading())
                .orElse(hit.snippet());
        return new Passage(hit.pageTitle(), hit.heading(), text);
    }
}
