package zone.ancap.mechamises.answering.application;

import java.util.Optional;
import zone.ancap.mechamises.answering.domain.PostId;
import zone.ancap.mechamises.answering.domain.Reply;
import zone.ancap.mechamises.answering.domain.ReplyText;

/** Port: posts replies in public. */
public interface ReplyPublisher {

    /**
     * Posts a reply.
     *
     * @throws PostingRefusedException if the reply was turned down and is certainly not posted
     * @throws ServiceUnavailableException if it is unknown whether the reply was posted
     */
    Reply publish(PostId mention, ReplyText text);

    /**
     * Looks for a reply by the bot to the mention, in case an earlier try got through after all.
     *
     * @throws ServiceUnavailableException if that cannot be found out right now
     */
    Optional<Reply> findReplyTo(PostId mention);
}
