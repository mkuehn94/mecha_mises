package zone.ancap.mechamises.domain.answering;

/** Identifies one post on X: a mention the bot received or a reply it posted. */
public record PostId(String value) {

    public PostId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("A post id needs a value");
        }
    }
}
