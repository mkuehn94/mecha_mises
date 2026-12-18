package zone.ancap.mechamises.application.knowledge.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import zone.ancap.mechamises.application.knowledge.port.out.Wiki;
import zone.ancap.mechamises.domain.knowledge.Passage;
import zone.ancap.mechamises.domain.knowledge.SearchHit;
import zone.ancap.mechamises.domain.knowledge.WikiPage;

/** Use case: finds the passages of one wiki that best match some search terms, and reads them in full. */
public class FindPassages {

    /** Some hits are ignored, so more are requested than needed. */
    private static final int HITS_PER_PASSAGE = 4;

    public record Selection(
            Wiki wiki, int maxPassages, Set<String> ignoredHeadings, Supplier<Optional<Selection>> backup) {
        public Selection(Wiki wiki, int maxPassages, Set<String> ignoredHeadings) {
            this(wiki, maxPassages, ignoredHeadings, Optional::empty);
        }
    }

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
        return using(selection -> matching(selection, searchTerms));
    }

    private static List<Passage> matching(Selection selection, String searchTerms) {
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
        using(selection -> {
            selection.wiki().checkAvailable();
            return null;
        });
    }

    private <T> T using(Function<Selection, T> operation) {
        var selection = current.get();
        try {
            return operation.apply(selection);
        } catch (WikiUnavailableException failure) {
            if (!failure.temporary()) throw failure;
            // Restart the whole lookup. A page path is meaningful only in the wiki that returned it.
            var backup = selection.backup().get().orElseThrow(() -> failure);
            return operation.apply(backup);
        }
    }

    private static Passage passageBehind(SearchHit hit, WikiPage page) {
        String text = page.section(hit.isIntroduction() ? hit.pageTitle() : hit.heading())
                .orElse(hit.snippet());
        return new Passage(hit.pageTitle(), hit.heading(), text);
    }
}
