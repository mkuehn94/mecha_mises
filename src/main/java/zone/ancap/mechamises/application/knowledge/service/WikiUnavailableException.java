package zone.ancap.mechamises.application.knowledge.service;

/** The wiki could not be reached or did not answer properly. */
public class WikiUnavailableException extends RuntimeException {

    /** A temporary outage permits one attempt with another configured wiki of the same language. */
    public static final class Temporary extends WikiUnavailableException {
        public Temporary(String message) {
            super(message);
        }
    }

    public boolean temporary() {
        return this instanceof Temporary;
    }

    public WikiUnavailableException(String message) {
        super(message);
    }

    public WikiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
