package zone.ancap.mechamises.domain.knowledge;

import java.net.URI;
import java.util.Objects;
import java.util.Set;

public record WikiServer(
        Language language,
        Protocol protocol,
        boolean enabled,
        URI endpoint,
        int timeoutSeconds,
        int maxHits,
        int maxPassages,
        Set<String> ignoredHeadings) {
    public enum Protocol {
        MCP,
        REST
    }

    public enum Language {
        DE,
        EN
    }

    public WikiServer {
        Objects.requireNonNull(language);
        Objects.requireNonNull(protocol);
        ignoredHeadings = Set.copyOf(ignoredHeadings);
        validateEndpoint(endpoint);
        if (timeoutSeconds < 1 || timeoutSeconds > 120 || maxPassages < 1 || maxPassages > maxHits || maxHits > 100)
            throw new IllegalArgumentException("Invalid wiki limits");
    }

    private static void validateEndpoint(URI url) {
        if (!"https".equals(url.getScheme())
                || url.getHost() == null
                || url.getUserInfo() != null
                || url.getFragment() != null
                || url.getQuery() != null
                || url.getPath().isBlank()) throw new IllegalArgumentException("Invalid HTTPS wiki endpoint");
    }
}
