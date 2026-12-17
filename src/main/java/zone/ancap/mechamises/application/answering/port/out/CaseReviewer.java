package zone.ancap.mechamises.application.answering.port.out;

import zone.ancap.mechamises.domain.answering.ReviewCase;
import zone.ancap.mechamises.domain.answering.ReviewCase.*;

public interface CaseReviewer {
    Evaluation evaluate(ReviewCase item, Policy policy);
}
