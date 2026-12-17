package zone.ancap.mechamises.inference.domain;

/** What a model call is for, so that costs can be traced to the job that caused them. */
public enum Purpose {
    CLASSIFICATION,
    SEARCH_TERMS,
    REPLY
}
