package zone.ancap.mechamises.policy.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** What has been used so far, seen from the moment a mention by one particular author arrives. */
public record Usage(
        int draftsThisHour,
        int draftsToday,
        int paidMentionsByAuthorToday,
        Optional<Instant> lastDraftForAuthor,
        int pendingDrafts,
        Usd inferenceSpentToday,
        Usd xSpentToday) {

    public Usage {
        Objects.requireNonNull(lastDraftForAuthor, "lastDraftForAuthor");
        Objects.requireNonNull(inferenceSpentToday, "inferenceSpentToday");
        Objects.requireNonNull(xSpentToday, "xSpentToday");
    }
}
