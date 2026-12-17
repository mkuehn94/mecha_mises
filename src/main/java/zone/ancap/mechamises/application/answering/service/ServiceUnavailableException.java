package zone.ancap.mechamises.application.answering.service;

/** A service needed to answer mentions is down. No more money should be spent until it is back. */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String service, Throwable cause) {
        super("Unavailable: " + service, cause);
    }
}
