package zone.ancap.mechamises.application.answering.service;

/** X turned down a reply. The message says why, in X's own words. */
public class PostingRefusedException extends RuntimeException {

    public PostingRefusedException(String reason, Throwable cause) {
        super(reason, cause);
    }
}
