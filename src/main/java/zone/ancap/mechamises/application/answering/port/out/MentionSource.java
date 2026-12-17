package zone.ancap.mechamises.application.answering.port.out;

import java.util.List;
import java.util.Optional;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.PostId;

/** Port: where mentions come from. */
public interface MentionSource {

    /** Tells whether the bot has an account to read mentions for. */
    boolean isConnected();

    /**
     * Returns the mentions that came after the newest known one. If none is known, returns those that came after the
     * account was connected. Every mention read costs money.
     *
     * @throws ServiceUnavailableException if the mentions cannot be read right now
     */
    List<Mention> newerThan(Optional<PostId> newestKnown);
}
