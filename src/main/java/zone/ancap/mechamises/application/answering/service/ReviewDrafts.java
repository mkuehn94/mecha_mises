package zone.ancap.mechamises.application.answering.service;

import java.time.Clock;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.application.answering.port.out.ReplyPublisher;
import zone.ancap.mechamises.application.xaccount.service.AccountSession;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.Draft.Status;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.domain.answering.Reply;
import zone.ancap.mechamises.domain.answering.ReplyText;

/**
 * Use case: an operator decides about drafts, and approved drafts are posted.
 *
 * <p>No draft is posted twice. The approval is stored before posting starts. A draft that is already approved may
 * therefore have been posted by a try that seemed to fail, so the bot looks for the reply before it tries again.
 * Only one decision is carried out at a time.
 */
public class ReviewDrafts {

    private final Drafts drafts;
    private final ReplyPublisher publisher;
    private final AnsweringSettings.Provider settings;
    private final Clock clock;

    public ReviewDrafts(Drafts drafts, ReplyPublisher publisher, AnsweringSettings.Provider settings, Clock clock) {
        this.drafts = drafts;
        this.publisher = publisher;
        this.settings = settings;
        this.clock = clock;
    }

    /** Returns the drafts that still need the operator: those nobody reviewed, and those that could not be posted. */
    public List<Draft> open() {
        expireOverdue();
        return drafts.open();
    }

    public synchronized void edit(DraftId id, Operator actor, int version, String text) {
        try (var session = AccountSession.use()) {
            expireOverdue();
            Draft draft = get(id);
            draft.checkVersion(version);
            ReplyText replacement = ReplyText.fitting(text, settings.current().maxReplyLength());
            drafts.save(draft.edit(replacement, actor, clock.instant()));
        }
    }

    /** A lookup never sends a post. An absent match leaves the draft awaiting an explicit decision. */
    public synchronized boolean reconcile(DraftId id) {
        try (var session = AccountSession.use()) {
            Draft draft = get(id);
            if (!(draft.status() instanceof Status.Approved)) throw new ConcurrentModificationException();
            var existing = publisher.findReplyTo(draft.mention(), draft.text());
            existing.ifPresent(reply -> drafts.save(draft.markPosted(reply)));
            return existing.isPresent();
        }
    }

    public synchronized void requestPublication(DraftId id, Operator by, int version, UUID requestId, boolean retry) {
        try (var session = AccountSession.use()) {
            expireOverdue();
            Draft draft = get(id);
            draft.checkVersion(version);
            boolean allowed =
                    retry ? draft.status() instanceof Status.Approved : draft.status() instanceof Status.Pending;
            if (!allowed || !drafts.claim(requestId, draft, by, retry)) {
                throw new ConcurrentModificationException("Duplicate request or changed draft");
            }
            post(id, by, version);
        }
    }

    /** Approves a draft and posts it. Does nothing if it is posted already. */
    public void post(DraftId id, Operator operator) {
        post(id, operator, 0);
    }

    public synchronized void post(DraftId id, Operator operator, int version) {
        try (var session = AccountSession.use()) {
            expireOverdue();
            Draft draft = get(id);
            draft.checkVersion(version);
            if (draft.status() instanceof Status.Posted) {
                return;
            }
            if (draft.status() instanceof Status.Approved) {
                drafts.save(draft.markPosted(publisher.retry(draft.mention(), draft.text())));
                return;
            }
            Draft approved = draft.approve(operator, clock.instant());
            drafts.save(approved);
            publishFirstAttempt(draft, approved);
        }
    }

    /** Denies a draft for good. If an earlier try to post it got through after all, records that instead. */
    public void deny(DraftId id, Operator operator) {
        deny(id, operator, 0);
    }

    public synchronized void deny(DraftId id, Operator operator, int version) {
        try (var session = AccountSession.use()) {
            expireOverdue();
            Draft draft = get(id);
            draft.checkVersion(version);
            Optional<Reply> earlierReply = draft.status() instanceof Status.Approved
                    ? publisher.findReplyTo(draft.mention(), draft.text())
                    : Optional.empty();
            drafts.save(earlierReply.map(draft::markPosted).orElseGet(() -> draft.deny(operator, clock.instant())));
        }
    }

    public synchronized void expireOverdue() {
        try (var session = AccountSession.use()) {
            expirePending();
        }
    }

    private void expirePending() {
        for (Draft draft : drafts.open()) {
            Draft checked = draft.expireIfOverdue(settings.current().reviewPeriod(), clock.instant());
            if (!checked.equals(draft)) {
                drafts.save(checked);
            }
        }
    }

    private void publishFirstAttempt(Draft pending, Draft approved) {
        try {
            var reply = publisher.publish(approved.mention(), approved.text());
            drafts.save(approved.markPosted(reply));
        } catch (PostingRefusedException refusal) {
            // Only a definitive refusal of the first attempt is safe to edit again.
            drafts.save(pending);
            throw refusal;
        }
    }

    private Draft get(DraftId id) {
        return drafts.find(id).orElseThrow(() -> new NoSuchElementException("No draft has the id " + id.value()));
    }
}
