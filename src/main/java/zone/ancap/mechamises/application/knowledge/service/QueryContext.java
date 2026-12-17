package zone.ancap.mechamises.application.knowledge.service;

/** Metadata bound for the duration of a mention, including its wiki requests. */
public final class QueryContext {
    public static final ScopedValue<String> MENTION = ScopedValue.newInstance();
    public static final ScopedValue<Boolean> TEST = ScopedValue.newInstance();

    public static final ScopedValue<String> MODEL = ScopedValue.newInstance();

    public static final ScopedValue<Long> STEP = ScopedValue.newInstance();

    public static final ScopedValue<Long> POLL = ScopedValue.newInstance();

    private QueryContext() {}
}
