package zone.ancap.mechamises.domain.answering;

/** The result of a first look at a mention. */
public sealed interface Assessment {

    record WorthAnswering() implements Assessment {}

    /** Simple rules cannot tell; a closer look is needed before spending money on an answer. */
    record Unsure() implements Assessment {}

    record Ignore(IgnoreReason reason) implements Assessment {}
}
