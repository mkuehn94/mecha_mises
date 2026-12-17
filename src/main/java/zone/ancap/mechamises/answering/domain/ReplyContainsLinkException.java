package zone.ancap.mechamises.answering.domain;

/** A text was proposed as a reply but contains a link. */
public final class ReplyContainsLinkException extends UnacceptableReplyException {

    public ReplyContainsLinkException() {
        super("A reply must not contain a link; name the source in words instead");
    }
}
