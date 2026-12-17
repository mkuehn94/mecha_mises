package zone.ancap.mechamises.answering.domain;

/** A step was attempted that the draft's current status does not allow, such as approving a denied draft. */
public class IllegalDraftTransitionException extends RuntimeException {

    public IllegalDraftTransitionException(String step, Draft.Status status) {
        super("Cannot %s a draft that is %s".formatted(step, status.name()));
    }
}
