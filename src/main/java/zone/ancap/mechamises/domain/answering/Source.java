package zone.ancap.mechamises.domain.answering;

import java.util.Objects;

/** A passage from the literature on which a reply can be based. */
public record Source(String title, String passage) {

    public Source {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(passage, "passage");
    }
}
