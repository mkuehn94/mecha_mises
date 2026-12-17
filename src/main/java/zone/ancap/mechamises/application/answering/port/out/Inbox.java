package zone.ancap.mechamises.application.answering.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.PostId;

/** Port: keeps every mention that was read, so that none has to be paid for twice. */
public interface Inbox {

    /** Adds mentions. One that is already there stays as it is. */
    void addAll(Collection<Mention> mentions);

    Optional<PostId> newest();

    Optional<Mention> find(PostId id);

    /** Returns the mentions that were neither answered with a draft nor ignored yet, oldest first. */
    List<Mention> waiting();
}
