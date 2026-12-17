package zone.ancap.mechamises.domain.answering;

/** A person who reviews drafts. */
public record Operator(String name) {

    public Operator {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("An operator needs a name");
        }
    }
}
