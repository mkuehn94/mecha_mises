package zone.ancap.mechamises.domain.answering;

/** A text was proposed as a reply but breaks a rule every reply has to follow. The message says which one. */
public abstract sealed class UnacceptableReplyException extends IllegalArgumentException
        permits EmptyReplyException, ReplyContainsLinkException, ReplyTooLongException {

    protected UnacceptableReplyException(String message) {
        super(message);
    }
}
