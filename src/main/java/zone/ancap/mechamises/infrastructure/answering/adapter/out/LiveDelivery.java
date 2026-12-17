package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.port.out.ProcessingSteps;
import zone.ancap.mechamises.application.answering.port.out.ReplyPublisher;
import zone.ancap.mechamises.application.answering.service.*;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.answering.*;

/** Checks the actual target again immediately before dispatch. */
public record LiveDelivery(XReplies replies, Operations operations, Jdbi db, Clock clock, ProcessingSteps steps)
        implements ReplyPublisher {
    private static final ScopedValue<Long> AUTOMATIC = ScopedValue.newInstance();

    @Override
    public Optional<Reply> findReplyTo(PostId id, ReplyText text) {
        return ScopedValue.where(QueryContext.MENTION, id.value())
                .call(() -> steps.run("reconcile", () -> replies.findReplyTo(id, text)));
    }

    @Override
    public Reply retry(PostId id, ReplyText text) {
        // Every live dispatch already reconciles, including the first attempt.
        return publish(id, text);
    }

    @Override
    public Reply publish(PostId id, ReplyText text) {
        return ScopedValue.where(QueryContext.MENTION, id.value())
                .call(() -> steps.run("publish", () -> dispatch(id, text)));
    }

    private Reply dispatch(PostId id, ReplyText text) {
        ensureEligible(id);
        var existing = replies.findReplyTo(id, text);
        if (existing.isPresent()) return existing.get();
        if (!replies.originalExists(id)) throw new PostingRefusedException("Original no longer available", null);
        ensureEligible(id);
        return replies.publish(id, text);
    }

    private void ensureEligible(PostId id) {
        var policy = operations.current();
        if (policy.stopped() || (AUTOMATIC.isBound() && !policy.canPublishAutomatically(AUTOMATIC.get()))) {
            throw new PostingRefusedException("Publishing paused", null);
        }
        var allowed = db.withHandle(
                h -> h.createQuery("""
            SELECT created_at FROM active_mention m
            WHERE id=? AND addresses_bot=1 AND created_at IS NOT NULL
              AND NOT EXISTS(SELECT 1 FROM opt_out o WHERE o.x_account_id=m.x_account_id AND o.author_id=m.author_id)
            """).bind(0, id.value()).mapTo(Long.class).findOne());
        if (allowed.isEmpty()
                || new ResponseWindow(clock.instant(), policy.maxAgeHours())
                        .expired(Instant.ofEpochMilli(allowed.get()))) {
            throw new PostingRefusedException("Missing, expired or opted-out mention", null);
        }
    }

    public static void automatically(long version, Runnable send) {
        ScopedValue.where(AUTOMATIC, version).run(send);
    }
}
