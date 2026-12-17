package zone.ancap.mechamises.application.answering.port.out;

import java.util.EnumSet;
import java.util.List;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Source;

/** Port: finds passages in the literature, best match first. */
public interface Literature {

    /**
     * Makes sure that sources can be looked up. Costs nothing.
     *
     * @throws ServiceUnavailableException if they cannot
     */
    EnumSet<Language> checkAvailable();

    final class Outage extends ServiceUnavailableException {
        public Outage(Language language, Throwable cause) {
            super("wiki (" + language + ")", cause);
        }
    }

    List<Source> find(String searchTerms, Language language);
}
