package zone.ancap.mechamises.application.xaccount.service;

/** X understood a request and refused it. Trying again will not help. */
public class XRefusedException extends RuntimeException {

    public XRefusedException(String message, Throwable cause) {
        super(message, cause);
    }
}
