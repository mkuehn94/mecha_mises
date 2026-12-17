package zone.ancap.mechamises.application.answering.service;

/** The numbers the operator can change, each with the range in which it makes sense. */
public enum AnsweringSetting {
    FEWEST_WORDS(1, 50),
    MOST_CHARACTERS(50, 25_000),
    OPENING_LENGTH(50, 2_000),
    MAX_REPLY_LENGTH(50, 25_000),
    MOST_TRIES(1, 20),
    REVIEW_HOURS(1, 720);

    private final int smallest;
    private final int largest;

    AnsweringSetting(int smallest, int largest) {
        this.smallest = smallest;
        this.largest = largest;
    }

    public int smallest() {
        return smallest;
    }

    public int largest() {
        return largest;
    }

    public boolean accepts(int value) {
        return value >= smallest && value <= largest;
    }
}
