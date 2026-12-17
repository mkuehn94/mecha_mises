package zone.ancap.mechamises.answering.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.answering.domain.Draft.Status.Approved;
import zone.ancap.mechamises.answering.domain.Draft.Status.Denied;
import zone.ancap.mechamises.answering.domain.Draft.Status.Expired;
import zone.ancap.mechamises.answering.domain.Draft.Status.Pending;
import zone.ancap.mechamises.answering.domain.Draft.Status.Posted;

class DraftTest {

    private static final Instant WRITTEN_AT = Instant.parse("2026-12-17T10:00:00Z");
    private static final Instant REVIEWED_AT = WRITTEN_AT.plus(Duration.ofMinutes(5));
    private static final Duration REVIEW_PERIOD = Duration.ofHours(48);
    private static final Instant REVIEW_DEADLINE = WRITTEN_AT.plus(REVIEW_PERIOD);
    private static final Operator OPERATOR = new Operator("admin");
    private static final Review REVIEW = new Review(OPERATOR, REVIEWED_AT);
    private static final Reply REPLY = new Reply(new PostId("2002"), REVIEWED_AT.plusSeconds(1));

    @Test
    void isPendingOnceWritten() {
        assertThat(pendingDraft().status()).isEqualTo(new Pending());
    }

    @Test
    void recordsWhoApprovedItAndWhen() {
        Draft approved = pendingDraft().approve(OPERATOR, REVIEWED_AT);

        assertThat(approved.status()).isEqualTo(new Approved(REVIEW));
    }

    @Test
    void recordsWhoDeniedItAndWhen() {
        Draft denied = pendingDraft().deny(OPERATOR, REVIEWED_AT);

        assertThat(denied.status()).isEqualTo(new Denied(REVIEW));
    }

    @Test
    void keepsItsApprovalAndGainsTheReplyOncePosted() {
        Draft posted = approvedDraft().markPosted(REPLY);

        assertThat(posted.status()).isEqualTo(new Posted(REVIEW, REPLY));
    }

    @Test
    void cannotBePostedWithoutApproval() {
        assertThatThrownBy(() -> pendingDraft().markPosted(REPLY))
                .isInstanceOf(IllegalDraftTransitionException.class)
                .hasMessage("Cannot post a draft that is pending");
    }

    @Test
    void cannotBeReviewedTwice() {
        Draft approved = approvedDraft();

        assertThatThrownBy(() -> approved.approve(OPERATOR, REVIEWED_AT))
                .isInstanceOf(IllegalDraftTransitionException.class)
                .hasMessage("Cannot approve a draft that is approved");
    }

    @Test
    void canStillBeWithdrawnUntilItIsPosted() {
        assertThat(approvedDraft().deny(OPERATOR, REVIEWED_AT).status()).isEqualTo(new Denied(REVIEW));

        Draft posted = approvedDraft().markPosted(REPLY);
        assertThatThrownBy(() -> posted.deny(OPERATOR, REVIEWED_AT))
                .isInstanceOf(IllegalDraftTransitionException.class)
                .hasMessage("Cannot deny a draft that is posted");
    }

    @Test
    void isFinalOnceDenied() {
        Draft denied = pendingDraft().deny(OPERATOR, REVIEWED_AT);

        assertThatThrownBy(() -> denied.approve(OPERATOR, REVIEWED_AT))
                .isInstanceOf(IllegalDraftTransitionException.class)
                .hasMessage("Cannot approve a draft that is denied");
        assertThatThrownBy(() -> denied.markPosted(REPLY))
                .isInstanceOf(IllegalDraftTransitionException.class)
                .hasMessage("Cannot post a draft that is denied");
    }

    @Test
    void cannotBePostedTwice() {
        Draft posted = approvedDraft().markPosted(REPLY);

        assertThatThrownBy(() -> posted.markPosted(REPLY))
                .isInstanceOf(IllegalDraftTransitionException.class)
                .hasMessage("Cannot post a draft that is posted");
    }

    @Test
    void expiresWhenNobodyReviewsItWithinTheReviewPeriod() {
        Draft expired = pendingDraft().expireIfOverdue(REVIEW_PERIOD, REVIEW_DEADLINE);

        assertThat(expired.status()).isEqualTo(new Expired(REVIEW_DEADLINE));
    }

    @Test
    void staysPendingWhileTheReviewPeriodIsRunning() {
        Draft stillPending = pendingDraft().expireIfOverdue(REVIEW_PERIOD, REVIEW_DEADLINE.minusSeconds(1));

        assertThat(stillPending.status()).isEqualTo(new Pending());
    }

    @Test
    void doesNotExpireOnceReviewed() {
        Draft approved = approvedDraft();

        assertThat(approved.expireIfOverdue(REVIEW_PERIOD, REVIEW_DEADLINE)).isEqualTo(approved);
    }

    @Test
    void cannotBeApprovedOnceExpired() {
        Draft expired = pendingDraft().expireIfOverdue(REVIEW_PERIOD, REVIEW_DEADLINE);

        assertThatThrownBy(() -> expired.approve(OPERATOR, REVIEW_DEADLINE))
                .isInstanceOf(IllegalDraftTransitionException.class)
                .hasMessage("Cannot approve a draft that is expired");
    }

    private static Draft pendingDraft() {
        DraftId id = new DraftId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        PostId mention = new PostId("1001");
        return Draft.write(id, mention, new ReplyText("Taxation is theft."), List.of(), WRITTEN_AT);
    }

    private static Draft approvedDraft() {
        return pendingDraft().approve(OPERATOR, REVIEWED_AT);
    }
}
