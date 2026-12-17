package zone.ancap.mechamises.domain.knowledge;

import java.util.Objects;

/** A section of a wiki page, as plain text. */
public record Passage(String pageTitle, String heading, String text) {

    public Passage {
        Objects.requireNonNull(pageTitle, "pageTitle");
        Objects.requireNonNull(heading, "heading");
        Objects.requireNonNull(text, "text");
    }
}
