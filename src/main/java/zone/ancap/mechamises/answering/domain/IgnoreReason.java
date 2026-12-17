package zone.ancap.mechamises.answering.domain;

/** Why a mention gets no answer. */
public enum IgnoreReason {
    /** The mention tags the bot without saying anything. */
    NOTHING_ASKED,
    /** A closer look showed trolling, an insult or rambling rather than a question. */
    NOT_SERIOUS,
    /** A limit or budget set by the operator is used up. */
    LIMIT_REACHED,
    /** The literature has nothing on the question, and the bot does not answer without a source. */
    NO_SOURCE_FOUND,
    /** The model kept writing replies that break the rules, such as replies with a link. */
    NO_ACCEPTABLE_REPLY
}
