package zone.ancap.mechamises.domain.answering;

/** A text was proposed as a reply but exceeds the length a reply may have. */
public final class ReplyTooLongException extends UnacceptableReplyException {

    public ReplyTooLongException(int length, int maxLength) {
        super("The reply has %d characters, but at most %d are allowed".formatted(length, maxLength));
    }
}
