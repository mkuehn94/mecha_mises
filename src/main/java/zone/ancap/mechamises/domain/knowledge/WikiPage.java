package zone.ancap.mechamises.domain.knowledge;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** A wiki page, written in Markdown. */
public record WikiPage(String markdown) {

    private static final Pattern HEADING = Pattern.compile("#{1,6} +(.*)");

    /** Matches {@code [[Page]]}, {@code [[Page|shown text]]} and {@code [[relation::Page]]}. */
    private static final Pattern WIKI_LINK = Pattern.compile("\\[\\[(?:[^\\]|]*::)?(?:[^\\]|]*\\|)?([^\\]|]+)]]");

    public WikiPage {
        Objects.requireNonNull(markdown, "markdown");
    }

    /** Returns the text between the given heading and the next one, with wiki links turned into plain text. */
    public Optional<String> section(String heading) {
        String text = markdown.lines()
                .dropWhile(line -> !isHeading(line, heading))
                .skip(1)
                .takeWhile(line -> !HEADING.matcher(line).matches())
                .collect(Collectors.joining("\n"))
                .strip();
        return text.isEmpty() ? Optional.empty() : Optional.of(withoutWikiLinks(text));
    }

    private static boolean isHeading(String line, String heading) {
        var matcher = HEADING.matcher(line);
        return matcher.matches() && withoutWikiLinks(matcher.group(1)).strip().equals(heading);
    }

    private static String withoutWikiLinks(String text) {
        return WIKI_LINK.matcher(text).replaceAll("$1");
    }
}
