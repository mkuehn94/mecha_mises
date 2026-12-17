package zone.ancap.mechamises.answering.application;

import zone.ancap.mechamises.answering.domain.IgnoredMention;
import zone.ancap.mechamises.answering.domain.PostId;

/** Port: stores which mentions were ignored, and why. */
public interface IgnoredMentions {

    void save(IgnoredMention ignored);

    boolean contains(PostId mention);
}
