package zone.ancap.mechamises.application.answering.service;

import java.util.List;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Source;

/** The result of trying to write a reply. */
sealed interface Composition {

    record Written(ReplyText text, List<Source> sources) implements Composition {}

    record Failed(Rejection rejection) implements Composition {}
}
