package zone.ancap.mechamises.application.answering.service;

import java.time.Clock;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import zone.ancap.mechamises.application.answering.port.out.ReadingAllowance;
import zone.ancap.mechamises.application.answering.port.out.ReplyChecks;
import zone.ancap.mechamises.application.answering.port.out.ReplyChecks.Status;
import zone.ancap.mechamises.application.xaccount.service.AccountSession;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.RunPolicy;

/** Only the read-only lookup is exposed to this job. A negative result never authorizes a retry. */
public record ReconcileReplies(
        ReplyChecks checks,
        Supplier<RunPolicy> operations,
        ReadingAllowance budget,
        Predicate<DraftId> reconcile,
        Clock clock) {

    public void next() {
        try (var session = AccountSession.use()) {
            var settings = checks.current();
            if (!settings.enabled() || settings.account().isBlank() || paused()) return;
            checks.pending().stream()
                    .filter(s -> settings.due(s.startedAt(), s.attempts(), s.lastCheck(), clock.instant()))
                    .findFirst()
                    .ifPresent(s -> lookup(UUID.fromString(s.draftId()), true));
        }
    }

    public Status manual(UUID draftId) {
        try (var session = AccountSession.use()) {
            return paused() ? Status.PAUSED : lookup(draftId, false);
        }
    }

    private boolean paused() {
        return operations.get().stopped() || !budget.mayRead();
    }

    private Status lookup(UUID id, boolean automatic) {
        checks.begin(id.toString(), clock.instant(), automatic);
        Status status = Status.INCOMPLETE;
        try {
            status = reconcile.test(new DraftId(id)) ? Status.FOUND : Status.NOT_FOUND;
            return status;
        } catch (ServiceUnavailableException unavailable) {
            return Status.INCOMPLETE;
        } finally {
            checks.finish(id.toString(), status);
        }
    }
}
