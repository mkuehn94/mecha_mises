package zone.ancap.mechamises.application.answering.port.out;

import java.math.BigDecimal;
import java.util.List;
import zone.ancap.mechamises.domain.answering.*;
import zone.ancap.mechamises.domain.answering.ReviewCase.*;

public interface Cases {
    List<ReviewCase> open();

    ReviewCase get(String mention);

    List<Event> history(String mention);

    Policy policy(IgnoreReason reason);

    void configure(Policy policy, String actor);

    BigDecimal spent(IgnoreReason reason);

    void transition(ReviewCase expected, Event event, Draft draft);
}
