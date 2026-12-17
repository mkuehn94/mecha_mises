package zone.ancap.mechamises.answering.application;

import zone.ancap.mechamises.answering.domain.IgnoreReason;

/** The decision not to answer a mention, and what led to it. */
record Rejection(IgnoreReason reason, String detail) {}
