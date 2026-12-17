package zone.ancap.mechamises.application.answering.service;

import zone.ancap.mechamises.domain.answering.IgnoreReason;

/** The decision not to answer a mention, and what led to it. */
record Rejection(IgnoreReason reason, String detail) {}
