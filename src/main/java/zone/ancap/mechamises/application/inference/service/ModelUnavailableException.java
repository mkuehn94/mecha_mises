package zone.ancap.mechamises.application.inference.service;

/** The model service could not be reached, refused the request or did not answer properly.
 * The message is shown to operators. Never include a raw provider error, credentials or user input. */
public class ModelUnavailableException extends RuntimeException {

    public ModelUnavailableException(String message) {
        super(message);
    }

    public ModelUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
