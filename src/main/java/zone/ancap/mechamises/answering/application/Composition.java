package zone.ancap.mechamises.answering.application;

import zone.ancap.mechamises.answering.domain.ReplyText;

/** The result of trying to write a reply. */
sealed interface Composition {

    record Written(ReplyText text) implements Composition {}

    record Failed(Rejection rejection) implements Composition {}
}
