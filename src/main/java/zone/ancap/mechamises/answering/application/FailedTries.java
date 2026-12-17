package zone.ancap.mechamises.answering.application;

import zone.ancap.mechamises.answering.domain.PostId;

/** Port: counts how often handling a mention failed, so that the bot can give up on it. */
public interface FailedTries {

    /** Adds a failed try and returns how many there are now. */
    int add(PostId mention);
}
