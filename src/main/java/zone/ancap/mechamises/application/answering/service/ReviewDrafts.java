package zone.ancap.mechamises.application.answering.service;

import java.time.Clock;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.application.answering.port.out.ReplyPublisher;
import zone.ancap.mechamises.application.xaccount.service.AccountSession;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.Draft.Status;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.domain.answering.Reply;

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

    /** Approves a draft and posts it. Does nothing if it is posted already. */
    public synchronized void post(DraftId id, Operator operator) {
        try (var session = AccountSession.use()) {
            expireOverdue();
            Draft draft = get(id);
            if (draft.status() instanceof Status.Posted) {
                return;
            }
            if (draft.status() instanceof Status.Approved) {
                Optional<Reply> earlierReply = publisher.findReplyTo(draft.mention(), draft.text());
                drafts.save(draft.markPosted(earlierReply.orElseGet(() -> publish(draft))));
                return;
            }
            Draft approved = draft.approve(operator, clock.instant());
            drafts.save(approved);
            drafts.save(approved.markPosted(publish(approved)));
        }
    }

    /** Denies a draft for good. If an earlier try to post it got through after all, records that instead. */
    public synchronized void deny(DraftId id, Operator operator) {
        try (var session = AccountSession.use()) {
            expireOverdue();
            Draft draft = get(id);
            Optional<Reply> earlierReply = draft.status() instanceof Status.Approved
                    ? publisher.findReplyTo(draft.mention(), draft.text())
                    : Optional.empty();
            drafts.save(earlierReply.map(draft::markPosted).orElseGet(() -> draft.deny(operator, clock.instant())));
        }
    }

    public synchronized void expireOverdue() {
        try (var session = AccountSession.use()) {
            for (Draft draft : drafts.open()) {
                Draft checked = draft.expireIfOverdue(settings.current().reviewPeriod(), clock.instant());
                if (!checked.equals(draft)) {
                    drafts.save(checked);
                }
            }
        }
    }

    private Reply publish(Draft draft) {
        return publisher.publish(draft.mention(), draft.text());
    }

    private Draft get(DraftId id) {
        return drafts.find(id).orElseThrow(() -> new NoSuchElementException("No draft has the id " + id.value()));
    }
}
