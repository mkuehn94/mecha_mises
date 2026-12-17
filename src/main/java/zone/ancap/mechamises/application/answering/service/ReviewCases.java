package zone.ancap.mechamises.application.answering.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import zone.ancap.mechamises.application.answering.port.in.*;
import zone.ancap.mechamises.application.answering.port.out.CaseReviewer;
import zone.ancap.mechamises.application.answering.port.out.Cases;
import zone.ancap.mechamises.application.xaccount.service.AccountSession;
import zone.ancap.mechamises.domain.answering.*;
import zone.ancap.mechamises.domain.answering.ReviewCase.*;

public record ReviewCases(
        Cases cases,
        CaseReviewer reviewer,
        Operations operations,
        AnsweringSettings.Provider settings,
        LimitReport limits,
        BiConsumer<Long, Draft> publish,
        Clock clock) {
    public void act(Command command, String actor) {
        try (var session = AccountSession.use()) {
            var item = cases.get(command.mention());
            if (!item.account().equals(command.account()) || item.revision() != command.revision())
                throw new ConcurrentModificationException();
            var text = Objects.requireNonNullElse(command.text(), item.text());
            switch (command.action()) {
                case TAKE -> move(item, Owner.HUMAN, text, actor, null);
                case DENY -> move(item, Owner.DENIED, text, actor, null);
                case DRAFT -> move(item, Owner.DRAFT, text, actor, draft(item, text, List.of()));
                case MODEL -> assess(item, cases.policy(item.reason()), operations.current(), actor, false, text);
            }
        }
    }

    /** At most one new case per tick. Anything unresolved becomes a human task. */
    public void next() {
        try (var session = AccountSession.use()) {
            var mode = operations.current();
            if (mode.stopped() || !mode.automatic()) return;
            for (var item : cases.open()) {
                var policy = cases.policy(item.reason());
                if (item.eligible(policy, mode, clock.instant())) {
                    assess(item, policy, mode, "automatic", true, item.text());
                    return;
                }
            }
        }
    }

    private Draft draft(ReviewCase item, String text, List<Source> sources) {
        if (!item.fresh(operations.current(), clock.instant())) throw new IllegalArgumentException("Expired");
        var reply = ReplyText.fitting(text, settings.current().maxReplyLength());
        return Draft.write(new DraftId(UUID.randomUUID()), new PostId(item.mention()), reply, sources, clock.instant());
    }

    private void move(ReviewCase item, Owner owner, String text, String actor, Draft draft) {
        var event = new Event(item.revision() + 1, owner, text, null, "", "", BigDecimal.ZERO, actor, clock.instant());
        cases.transition(item, event, draft);
    }

    private boolean budgetAvailable(Policy policy) {
        return cases.spent(policy.reason()).compareTo(policy.dailyLimit()) < 0
                && limits.gauges().stream().noneMatch(g -> g.used().compareTo(g.allowed()) >= 0);
    }

    private void assess(ReviewCase item, Policy policy, RunPolicy mode, String actor, boolean automatic, String text) {
        if (item.owner() == Owner.MODEL || mode.stopped() || !item.fresh(mode, clock.instant()))
            throw new IllegalArgumentException();
        move(item, Owner.MODEL, text, actor, null);
        var running = cases.get(item.mention());
        if (running.revision() != item.revision() + 1) return;
        Evaluation result = evaluate(running, policy);
        var draft = asDraft(running, result);
        finish(running, actor, result, draft);
        if (automatic && draft != null && maySend(policy, mode, result)) publish.accept(mode.version(), draft);
    }

    private Evaluation evaluate(ReviewCase item, Policy policy) {
        try {
            if (!budgetAvailable(policy)) return unresolved(item, "LIMIT_REACHED");
            return reviewer.evaluate(item, policy);
        } catch (RuntimeException failure) {
            return unresolved(item, "UNAVAILABLE");
        }
    }

    private Evaluation unresolved(ReviewCase item, String reason) {
        return new Evaluation("", item.text(), reason, BigDecimal.ZERO, List.of(), false);
    }

    private Draft asDraft(ReviewCase item, Evaluation result) {
        if (!result.supported()) return null;
        try {
            return draft(item, result.reply(), result.sources());
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private void finish(ReviewCase item, String actor, Evaluation result, Draft draft) {
        var evidence = result.sources().stream()
                .map(s -> s.title() + "\n" + s.passage())
                .collect(Collectors.joining("\n\n"));
        var event = new Event(
                item.revision() + 1,
                draft == null ? Owner.HUMAN : Owner.DRAFT,
                result.reply(),
                result.model(),
                evidence,
                result.explanation(),
                result.cost(),
                actor,
                clock.instant());
        cases.transition(item, event, draft);
    }

    private boolean maySend(Policy policy, RunPolicy mode, Evaluation result) {
        return policy.allowPublish()
                && result.cost().signum() > 0
                && cases.policy(policy.reason()).equals(policy)
                && operations.current().canPublishAutomatically(mode.version());
    }
}
