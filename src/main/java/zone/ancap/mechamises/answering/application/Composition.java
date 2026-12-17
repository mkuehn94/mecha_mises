package zone.ancap.mechamises.answering.application;

import java.util.List;
import zone.ancap.mechamises.answering.domain.ReplyText;
import zone.ancap.mechamises.answering.domain.Source;

/** The result of trying to write a reply. */
sealed interface Composition {

    record Written(ReplyText text, List<Source> sources) implements Composition {}

    record Failed(Rejection rejection) implements Composition {}
}
