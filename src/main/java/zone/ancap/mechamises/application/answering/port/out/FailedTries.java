package zone.ancap.mechamises.application.answering.port.out;

import zone.ancap.mechamises.domain.answering.PostId;

/** Port: counts how often handling a mention failed, so that the bot can give up on it. */
public interface FailedTries {

    /** Adds a failed try and returns how many there are now. */
    int add(PostId mention);

    /** Keep this mention eligible for the next polling round without counting a failure. */
    void defer(PostId mention, String reason);
}
