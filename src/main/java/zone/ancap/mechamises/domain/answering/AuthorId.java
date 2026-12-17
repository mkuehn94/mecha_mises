package zone.ancap.mechamises.domain.answering;

/** Identifies the author of a post by X's permanent user id. Handles are not used, because they can be changed. */
public record AuthorId(String value) {

    public AuthorId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("An author id needs a value");
        }
    }
}
