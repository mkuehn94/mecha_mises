package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.UUID;
import java.util.function.BiConsumer;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.port.out.IgnoredMentions;
import zone.ancap.mechamises.application.answering.service.*;
import zone.ancap.mechamises.domain.answering.*;

/** Only a draft created by this invocation can be automatically dispatched. */
public record LiveInbox(
        Operations ops, HandleMention handling, ReviewDrafts review, Jdbi db, IgnoredMentions ignored, Clock clock)
        implements BiConsumer<Mention, EnumSet<Language>> {
    @Override
    public void accept(Mention mention, EnumSet<Language> available) {
        RunPolicy policy = ops.current();
        if (policy.stopped() || !policy.polling()) return;
        var reason = excluded(mention, policy);
        if (reason != null) {
            ignored.save(new IgnoredMention(mention.id(), mention.author(), reason, reason.name(), clock.instant()));
            return;
        }
        handling.accept(mention, available);
        if (!policy.automatic() || !ops.current().canPublishAutomatically(policy.version())) return;
        var id = db.withHandle(
                h -> h.createQuery("SELECT id FROM active_draft WHERE mention_id=? AND status='pending' AND version=0")
                        .bind(0, mention.id().value())
                        .mapTo(String.class)
                        .findOne());
        id.ifPresent(value -> LiveDelivery.automatically(
                policy.version(),
                () -> review.requestPublication(
                        new DraftId(UUID.fromString(value)), new Operator("automatic"), 0, UUID.randomUUID(), false)));
    }

    private IgnoreReason excluded(Mention mention, RunPolicy policy) {
        return db.withHandle(h -> {
            if (h.createQuery("SELECT count(*) FROM opt_out WHERE x_account_id=? AND author_id=?")
                            .bind(0, policy.account())
                            .bind(1, mention.author().value())
                            .mapTo(Integer.class)
                            .one()
                    > 0) return IgnoreReason.OPT_OUT;
            var created = h.createQuery("SELECT created_at FROM active_mention WHERE id=? AND created_at IS NOT NULL")
                    .bind(0, mention.id().value())
                    .mapTo(Long.class)
                    .findOne();
            if (created.isEmpty()
                    || new ResponseWindow(clock.instant(), policy.maxAgeHours())
                            .expired(Instant.ofEpochMilli(created.get()))) return IgnoreReason.EXPIRED;
            return null;
        });
    }
}
