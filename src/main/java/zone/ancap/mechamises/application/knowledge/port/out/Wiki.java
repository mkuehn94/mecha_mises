package zone.ancap.mechamises.application.knowledge.port.out;

import java.util.List;
import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;
import zone.ancap.mechamises.domain.knowledge.SearchHit;
import zone.ancap.mechamises.domain.knowledge.WikiPage;

/** Port: a wiki in one language. How it is reached, over MCP or otherwise, is up to the adapter. */
public interface Wiki {

    /**
     * Makes sure that the wiki answers.
     *
     * @throws WikiUnavailableException if it does not
     */
    void checkAvailable();

    /**
     * Returns the sections that match the search terms, best match first.
     *
     * @throws WikiUnavailableException if the wiki does not answer properly
     */
    List<SearchHit> search(String searchTerms, int maxHits);

    /**
     * Returns the page at the path given by a search hit.
     *
     * @throws WikiUnavailableException if the wiki does not answer properly
     */
    WikiPage page(String path);
}
