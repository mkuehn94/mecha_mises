package zone.ancap.mechamises.answering.application;

import java.util.List;
import zone.ancap.mechamises.answering.domain.IgnoredMention;
import zone.ancap.mechamises.answering.domain.PostId;

/** Port: stores which mentions were ignored, and why. */
public interface IgnoredMentions {

    void save(IgnoredMention ignored);

    /** Returns the mentions ignored last, newest first. */
    List<IgnoredMention> recent(int most);

    boolean contains(PostId mention);
}
