package zone.ancap.mechamises.domain.answering;

/** Why a mention gets no answer. */
public enum IgnoreReason {
    /** Nobody typed the tag: X added it by itself, because the post is a reply in a thread the bot is part of. */
    NOT_ADDRESSED(false),
    /** The mention tags the bot without saying anything. */
    NOTHING_ASKED(false),
    /** A closer look showed trolling, an insult or rambling rather than a question. */
    NOT_SERIOUS(true),
    /** A limit or budget set by the operator is used up. */
    LIMIT_REACHED(false),
    /** The literature has nothing on the question, and the bot does not answer without a source. */
    NO_SOURCE_FOUND(true),
    /** The model kept writing replies that break the rules, such as replies with a link. */
    NO_ACCEPTABLE_REPLY(true),
    /** Handling the mention failed again and again, and it must not hold up the others. */
    GAVE_UP(true),
    EXPIRED(false),
    OPT_OUT(false);

    private final boolean costsMoney;

    IgnoreReason(boolean costsMoney) {
        this.costsMoney = costsMoney;
    }

    /** Tells whether a language model had to be asked to arrive at this reason. */
    public boolean costsMoney() {
        return costsMoney;
    }
}
