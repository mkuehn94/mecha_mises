package zone.ancap.mechamises.application.answering.port.out;

import java.util.Optional;
import zone.ancap.mechamises.application.answering.service.PostingRefusedException;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.Reply;
import zone.ancap.mechamises.domain.answering.ReplyText;

/** Port: posts replies in public. */
public interface ReplyPublisher {

    /**
     * Posts a reply.
     *
     * @throws PostingRefusedException if the reply was turned down and is certainly not posted
     * @throws ServiceUnavailableException if it is unknown whether the reply was posted
     */
    Reply publish(PostId mention, ReplyText text);

    /** Reconcile once before a manually requested retry. */
    default Reply retry(PostId mention, ReplyText text) {
        return findReplyTo(mention, text).orElseGet(() -> publish(mention, text));
    }

    /**
     * Looks for a reply by the bot to the mention, in case an earlier try got through after all.
     *
     * @throws ServiceUnavailableException if that cannot be found out right now
     */
    Optional<Reply> findReplyTo(PostId mention, ReplyText expected);
}
