package zone.ancap.mechamises.domain.knowledge;

import java.util.Objects;

/** A section that matches a search. The snippet is only a short extract of it. */
public record SearchHit(String path, String pageTitle, String heading, String snippet, Double score) {
    public SearchHit(String path, String pageTitle, String heading, String snippet) {
        this(path, pageTitle, heading, snippet, null);
    }

    public SearchHit {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(pageTitle, "pageTitle");
        Objects.requireNonNull(heading, "heading");
        Objects.requireNonNull(snippet, "snippet");
    }

    /** The text before the first section heading of a page is found without a heading of its own. */
    public boolean isIntroduction() {
        return heading.isEmpty();
    }
}
