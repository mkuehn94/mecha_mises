package zone.ancap.mechamises.domain.answering;

/** A version pins the settings that a particular operator or automatic run saw. */
public record RunPolicy(
        String account,
        long version,
        boolean polling,
        boolean stopped,
        boolean automatic,
        int intervalSeconds,
        int maxPauseSeconds,
        int pageSize,
        int pagesPerRound,
        int maxAgeHours,
        int checkPages) {
    public RunPolicy {
        within(intervalSeconds, 1, 86400);
        within(maxPauseSeconds, intervalSeconds, 604800);
        within(pageSize, 5, 100);
        within(pagesPerRound, 1, 100);
        within(maxAgeHours, 1, 24);
        within(checkPages, 1, 100);
        if (automatic && (account == null || account.isBlank())) throw new IllegalArgumentException("Connect X first");
    }

    private static void within(int value, int min, int max) {
        if (value < min || value > max) throw new IllegalArgumentException("Expected " + min + " to " + max);
    }

    public boolean canPublishAutomatically(long startedWith) {
        return automatic && !stopped && version == startedWith;
    }
}
