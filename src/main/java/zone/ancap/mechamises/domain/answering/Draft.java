package zone.ancap.mechamises.domain.answering;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * A reply proposed for one mention, waiting for an operator's decision.
 *
 * <p>A draft starts out pending. An operator approves or denies it; an approved draft is posted and becomes a
 * {@link Reply}. A denied draft is final, and a draft nobody reviews in time expires.
 *
 * <p>An approved draft can be withdrawn as long as it is not posted.
 *
 * <p>A draft never changes: every step returns the draft in its new status.
 */
public record Draft(
        DraftId id,
        PostId mention,
        ReplyText text,
        List<Source> sources,
        Instant writtenAt,
        Status status,
        List<Revision> revisions) {
    public record Revision(ReplyText previous, Operator editor, Instant at) {}

    public int version() {
        return revisions.size();
    }

    public void checkVersion(int expected) {
        if (version() != expected) throw new ConcurrentModificationException("The draft has changed");
    }

    public Draft edit(ReplyText replacement, Operator editor, Instant now) {
        return revise(replacement, sources, editor, now);
    }

    public Draft revise(ReplyText replacement, List<Source> evidence, Operator editor, Instant now) {
        requirePending("edit");
        var history = new ArrayList<>(revisions);
        history.add(new Revision(text, editor, now));
        return new Draft(id, mention, replacement, evidence, writtenAt, status, history);
    }

    /** Where a draft stands, together with the facts that only exist in that status. */
    public sealed interface Status {

        record Pending() implements Status {}

        record Approved(Review approval) implements Status {}

        record Denied(Review denial) implements Status {}

        record Expired(Instant at) implements Status {}

        record Posted(Review approval, Reply reply) implements Status {}

        default String name() {
            return getClass().getSimpleName().toLowerCase(Locale.ROOT);
        }
    }

    public Draft {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(mention, "mention");
        Objects.requireNonNull(text, "text");
        sources = List.copyOf(sources);
        revisions = List.copyOf(revisions);
        Objects.requireNonNull(writtenAt, "writtenAt");
        Objects.requireNonNull(status, "status");
    }

    public static Draft write(DraftId id, PostId mention, ReplyText text, List<Source> sources, Instant now) {
        return new Draft(id, mention, text, sources, now, new Status.Pending(), List.of());
    }

    public Draft approve(Operator operator, Instant now) {
        requirePending("approve");
        return in(new Status.Approved(new Review(operator, now)));
    }

    public Draft deny(Operator operator, Instant now) {
        if (!(status instanceof Status.Approved)) {
            requirePending("deny");
        }
        return in(new Status.Denied(new Review(operator, now)));
    }

    /** Records that the approved draft was posted on X. */
    public Draft markPosted(Reply reply) {
        if (!(status instanceof Status.Approved approved)) {
            throw new IllegalDraftTransitionException("post", status);
        }
        return in(new Status.Posted(approved.approval(), reply));
    }

    /** Expires a pending draft once the review period has passed; any other draft is returned unchanged. */
    public Draft expireIfOverdue(Duration reviewPeriod, Instant now) {
        boolean overdue = isPending() && !now.isBefore(writtenAt.plus(reviewPeriod));
        return overdue ? in(new Status.Expired(now)) : this;
    }

    private boolean isPending() {
        return status instanceof Status.Pending;
    }

    private void requirePending(String step) {
        if (!isPending()) {
            throw new IllegalDraftTransitionException(step, status);
        }
    }

    private Draft in(Status newStatus) {
        return new Draft(id, mention, text, sources, writtenAt, newStatus, revisions);
    }
}
