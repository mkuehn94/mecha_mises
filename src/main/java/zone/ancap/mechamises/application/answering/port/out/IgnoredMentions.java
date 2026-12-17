package zone.ancap.mechamises.application.answering.port.out;

import java.util.List;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.PostId;

/** Port: stores which mentions were ignored, and why. */
public interface IgnoredMentions {

    void save(IgnoredMention ignored);

    /** Returns the mentions ignored last, newest first. */
    List<IgnoredMention> recent(int most);

    boolean contains(PostId mention);
}
