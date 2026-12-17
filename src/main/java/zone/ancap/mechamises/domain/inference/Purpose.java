package zone.ancap.mechamises.domain.inference;

/** What a model call is for, so that costs can be traced to the job that caused them. */
public enum Purpose {
    CLASSIFICATION,
    SEARCH_TERMS,
    REPLY,
    REVIEW
}
