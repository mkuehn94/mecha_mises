package zone.ancap.mechamises.domain.answering;

import java.time.Instant;

public record CheckPolicy(
        String account,
        long version,
        boolean enabled,
        int initialDelaySeconds,
        int intervalSeconds,
        int maxAttempts,
        int pageSize) {
    public CheckPolicy {
        requireBetween(initialDelaySeconds, 0, 86400);
        requireBetween(intervalSeconds, 10, 86400);
        requireBetween(maxAttempts, 1, 100);
        requireBetween(pageSize, 5, 100);
    }

    private static void requireBetween(int value, int min, int max) {
        if (value < min || value > max) throw new IllegalArgumentException("Expected " + min + " to " + max);
    }

    public boolean due(Instant started, int attempts, Instant last, Instant now) {
        if (!enabled || attempts >= maxAttempts) return false;
        Instant next = last == null ? started.plusSeconds(initialDelaySeconds) : last.plusSeconds(intervalSeconds);
        return !now.isBefore(next);
    }
}
