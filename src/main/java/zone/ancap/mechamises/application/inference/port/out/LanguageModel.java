package zone.ancap.mechamises.application.inference.port.out;

import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.inference.ModelRequest;

/** Port: a service that runs language models. */
public interface LanguageModel {

    /**
     * Sends one request and waits for the answer. Every call costs money.
     *
     * @throws ModelUnavailableException if the service does not answer properly
     */
    Completion complete(ModelRequest request);
}
