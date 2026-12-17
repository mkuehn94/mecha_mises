package zone.ancap.mechamises.inference.domain;

import java.math.BigDecimal;
import java.util.Objects;

/** What a language model answered, and what that cost in US dollars. */
public record Completion(String text, long inputTokens, long outputTokens, BigDecimal costInUsd) {

    public Completion {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(costInUsd, "costInUsd");
    }
}
