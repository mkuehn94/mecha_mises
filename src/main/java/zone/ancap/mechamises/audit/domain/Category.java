package zone.ancap.mechamises.audit.domain;

/** What money is spent on. */
public enum Category {
    CLASSIFICATION(Provider.INFERENCE),
    SEARCH_TERMS(Provider.INFERENCE),
    REPLY(Provider.INFERENCE),
    X_MENTIONS(Provider.X),
    X_PARENT_POSTS(Provider.X);

    private final Provider provider;

    Category(Provider provider) {
        this.provider = provider;
    }

    public Provider provider() {
        return provider;
    }
}
