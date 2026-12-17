package zone.ancap.mechamises.domain.admin;

public record OverviewPolicy(String account, long version, int refreshSeconds, int pageSize, int retentionDays) {
    public OverviewPolicy {
        if (account == null || version < 0) throw new IllegalArgumentException();
        within(refreshSeconds, 2, 300);
        within(pageSize, 1, 200);
        within(retentionDays, 0, 3650);
    }

    private static void within(int value, int min, int max) {
        if (value < min || value > max) throw new IllegalArgumentException();
    }
}
