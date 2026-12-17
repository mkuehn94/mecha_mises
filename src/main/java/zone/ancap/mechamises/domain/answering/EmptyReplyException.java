package zone.ancap.mechamises.domain.answering;

/** A text was proposed as a reply but is empty. */
public final class EmptyReplyException extends UnacceptableReplyException {

    public EmptyReplyException() {
        super("A reply needs text");
    }
}
