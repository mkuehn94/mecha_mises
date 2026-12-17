package zone.ancap.mechamises.application.xaccount.service;

/** X could not be reached or could not answer right now. Trying again later may help. */
public class XUnavailableException extends RuntimeException {

    public XUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
