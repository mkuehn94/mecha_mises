package zone.ancap.mechamises.answering.domain;

/** A text was proposed as a reply but is empty. */
public final class EmptyReplyException extends UnacceptableReplyException {

    public EmptyReplyException() {
        super("A reply needs text");
    }
}
