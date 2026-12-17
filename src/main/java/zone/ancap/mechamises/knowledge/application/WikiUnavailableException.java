package zone.ancap.mechamises.knowledge.application;

/** The wiki could not be reached or did not answer properly. */
public class WikiUnavailableException extends RuntimeException {

    public WikiUnavailableException(String message) {
        super(message);
    }

    public WikiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
