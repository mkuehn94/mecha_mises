package zone.ancap.mechamises.answering.application;

import java.util.List;
import zone.ancap.mechamises.answering.domain.Language;
import zone.ancap.mechamises.answering.domain.Source;

/** Port: finds passages in the literature, best match first. */
public interface Literature {

    /**
     * Makes sure that sources can be looked up. Costs nothing.
     *
     * @throws ServiceUnavailableException if they cannot
     */
    void checkAvailable();

    List<Source> find(String searchTerms, Language language);
}
