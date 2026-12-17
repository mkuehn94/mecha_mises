package zone.ancap.mechamises.answering.application;

import java.util.Optional;
import zone.ancap.mechamises.answering.domain.Assessment;
import zone.ancap.mechamises.answering.domain.IgnoreReason;
import zone.ancap.mechamises.answering.domain.Mention;
import zone.ancap.mechamises.answering.domain.Question;

/** Decides whether a mention deserves an answer. The checks that cost nothing come first. */
public class MentionScreening {

    private final DraftAllowance allowance;
    private final MentionClassifier classifier;

    public MentionScreening(DraftAllowance allowance, MentionClassifier classifier) {
        this.allowance = allowance;
        this.classifier = classifier;
    }

    /** Returns why the mention is not answered, or nothing if it deserves an answer. */
    Optional<Rejection> screen(Mention mention, AnsweringSettings settings) {
        Assessment assessment = settings.triage().assess(mention);
        if (assessment instanceof Assessment.Ignore(IgnoreReason reason)) {
            return Optional.of(new Rejection(reason, explain(reason)));
        }
        Optional<String> limitReached = allowance.limitReachedFor(mention.author());
        if (limitReached.isPresent()) {
            return limitReached.map(limit -> new Rejection(IgnoreReason.LIMIT_REACHED, limit));
        }
        if (assessment instanceof Assessment.Unsure) {
            return takeCloserLook(Question.from(mention, settings.openingLength()));
        }
        return Optional.empty();
    }

    private static String explain(IgnoreReason reason) {
        return reason == IgnoreReason.NOT_ADDRESSED
                ? "X added the tag by itself, the author did not type it"
                : "The mention contains no words";
    }

    private Optional<Rejection> takeCloserLook(Question opening) {
        if (classifier.isSerious(opening)) {
            return Optional.empty();
        }
        String detail = "Judged by its opening: " + opening.text().value();
        return Optional.of(new Rejection(IgnoreReason.NOT_SERIOUS, detail));
    }
}
