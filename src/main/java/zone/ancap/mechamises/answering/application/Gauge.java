package zone.ancap.mechamises.answering.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/** How much of a limit is used, and when counting starts again at zero, if it does. */
public record Gauge(String limit, BigDecimal used, BigDecimal allowed, Optional<Instant> resetsAt) {}
