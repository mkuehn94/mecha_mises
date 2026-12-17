package zone.ancap.mechamises.policy.domain;

/** The limits that can keep the bot from writing a draft. */
public enum Limit {
    DRAFTS_PER_HOUR,
    DRAFTS_PER_DAY,
    DRAFTS_PER_AUTHOR_PER_DAY,
    AUTHOR_COOLDOWN,
    PENDING_DRAFTS,
    INFERENCE_BUDGET,
    X_BUDGET
}
