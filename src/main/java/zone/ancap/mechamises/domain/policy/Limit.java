package zone.ancap.mechamises.domain.policy;

/** The limits that can keep the bot from writing a draft. */
public enum Limit {
    DRAFTS_PER_HOUR,
    DRAFTS_PER_DAY,
    /** Counts every mention that cost money, even if it did not lead to a draft. */
    PAID_MENTIONS_PER_AUTHOR_PER_DAY,
    AUTHOR_COOLDOWN,
    PENDING_DRAFTS,
    INFERENCE_BUDGET,
    X_BUDGET
}
