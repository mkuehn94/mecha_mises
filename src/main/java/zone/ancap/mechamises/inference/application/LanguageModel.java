package zone.ancap.mechamises.inference.application;

import zone.ancap.mechamises.inference.domain.Completion;
import zone.ancap.mechamises.inference.domain.ModelRequest;

/** Port: a service that runs language models. */
public interface LanguageModel {

    /**
     * Sends one request and waits for the answer. Every call costs money.
     *
     * @throws ModelUnavailableException if the service does not answer properly
     */
    Completion complete(ModelRequest request);
}
