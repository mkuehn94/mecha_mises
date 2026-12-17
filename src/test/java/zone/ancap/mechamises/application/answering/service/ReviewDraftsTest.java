package zone.ancap.mechamises.application.answering.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.answering.port.out.ReplyPublisher;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.Draft.Status.Approved;
import zone.ancap.mechamises.domain.answering.Draft.Status.Denied;
import zone.ancap.mechamises.domain.answering.Draft.Status.Expired;
import zone.ancap.mechamises.domain.answering.Draft.Status.Posted;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.IllegalDraftTransitionException;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.Reply;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Review;
import zone.ancap.mechamises.domain.answering.Triage;

class ReviewDraftsTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final Operator OPERATOR = new Operator("admin");
    private static final Review REVIEW = new Review(OPERATOR, NOW);
    private static final Reply REPLY = new Reply(new PostId("2002"), NOW);
    private static final DraftId ID = new DraftId(UUID.randomUUID());

    private final FakeServices drafts = new FakeServices();
    private final FakeX x = new FakeX();
    private final ReviewDrafts review = new ReviewDrafts(
            drafts,
            x,
            () -> new AnsweringSettings(new Triage(3, 100), 20, 40, 3, Duration.ofHours(48)),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void reconciliationOnlyReadsEvenAfterAnAbsentOrFailedLookup() {
        drafts.save(draft(NOW).approve(OPERATOR, NOW));
        x.lookupFailure = new ServiceUnavailableException("X", null);
        assertThatThrownBy(() -> review.reconcile(ID)).isSameAs(x.lookupFailure);
        x.lookupFailure = null;
        assertThat(review.reconcile(ID)).isFalse();
        assertStatus(new Approved(REVIEW));
        x.existingReply = Optional.of(REPLY);
        assertThat(review.reconcile(ID)).isTrue();
        assertStatus(new Posted(REVIEW, REPLY));
        assertThatThrownBy(() -> review.reconcile(ID)).isInstanceOf(java.util.ConcurrentModificationException.class);
        assertThat(x.calls).containsExactly("look for 1001", "look for 1001", "look for 1001");
    }

    @Test
    void postsOnlyTheVersionThatTheOperatorReviewed() {
        writeDraft(NOW);
        review.edit(ID, OPERATOR, 0, "Updated.");
        assertThatThrownBy(() -> review.post(ID, OPERATOR, 0))
                .isInstanceOf(java.util.ConcurrentModificationException.class);
        assertThatThrownBy(() -> review.deny(ID, OPERATOR, 0))
                .isInstanceOf(java.util.ConcurrentModificationException.class);
        assertThatThrownBy(() -> review.edit(ID, OPERATOR, 0, "Old form"))
                .isInstanceOf(java.util.ConcurrentModificationException.class);
        assertThat(x.calls).isEmpty();
        review.post(ID, OPERATOR, 1);
        assertThat(x.calls).containsExactly("publish 1001: Updated.");
    }

    @Test
    void rejectsInvalidEditsWithoutChangingTheDraft() {
        writeDraft(NOW);
        assertThatThrownBy(() -> review.edit(ID, OPERATOR, 0, "x".repeat(41)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> review.edit(ID, OPERATOR, 0, "https://example.org"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(drafts.find(ID)).contains(draft(NOW));
        assertThat(x.calls).isEmpty();
    }

    @Test
    void requiresAnExplicitRetryAndANewRequestIdAfterATimeout() {
        writeDraft(NOW);
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        x.problem = new ServiceUnavailableException("X", null);
        assertThatThrownBy(() -> review.requestPublication(ID, OPERATOR, 0, first, false))
                .isSameAs(x.problem);
        assertThatThrownBy(() -> review.requestPublication(ID, OPERATOR, 0, first, true))
                .isInstanceOf(java.util.ConcurrentModificationException.class);
        assertThatThrownBy(() -> review.requestPublication(ID, OPERATOR, 0, second, false))
                .isInstanceOf(java.util.ConcurrentModificationException.class);
        assertThat(x.calls).hasSize(1);
        x.problem = null;
        review.requestPublication(ID, OPERATOR, 0, second, true);
        assertStatus(new Posted(REVIEW, REPLY));
    }

    @Test
    void neverContactsXForAnUnknownDraft() {
        assertThatThrownBy(() -> review.post(ID, OPERATOR))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining(ID.value().toString());
        assertThatThrownBy(() -> review.deny(ID, OPERATOR)).isInstanceOf(NoSuchElementException.class);

        assertThat(x.calls).isEmpty();
        assertThat(drafts.drafts).isEmpty();
    }

    @Test
    void allowsPostingImmediatelyBeforeExpiry() {
        writeDraft(NOW.minus(Duration.ofHours(48)).plusMillis(1));

        review.post(ID, OPERATOR);

        assertStatus(new Posted(REVIEW, REPLY));
        assertThat(x.calls).containsExactly("publish 1001: Yes.");
    }

    @Test
    void preservesTheReasonForARefusalAndDoesNotRetryAutomatically() {
        writeDraft(NOW);
        var cause = new IllegalArgumentException("Invalid post");
        x.problem = new PostingRefusedException("X refused this reply", cause);

        assertThatThrownBy(() -> review.post(ID, OPERATOR))
                .isSameAs(x.problem)
                .hasMessage("X refused this reply")
                .hasCause(cause);

        assertStatus(new Draft.Status.Pending());
        assertThat(x.calls).containsExactly("publish 1001: Yes.");
    }

    @Test
    void refusedRetryDoesNotEraseUncertaintyAboutTheFirstAttempt() {
        drafts.save(draft(NOW).approve(OPERATOR, NOW));
        x.problem = new PostingRefusedException("X refused retry", null);
        assertThatThrownBy(() -> review.post(ID, OPERATOR)).isSameAs(x.problem);
        assertStatus(new Approved(REVIEW));
    }

    @Test
    void doesNotPostOrDenyWhenAnEarlierReplyCannotBeChecked() {
        drafts.save(draft(NOW).approve(OPERATOR, NOW));
        x.lookupFailure = new ServiceUnavailableException("X", null);

        assertThatThrownBy(() -> review.post(ID, OPERATOR)).isSameAs(x.lookupFailure);
        assertThatThrownBy(() -> review.deny(ID, OPERATOR)).isSameAs(x.lookupFailure);

        assertStatus(new Approved(REVIEW));
        assertThat(x.calls).containsExactly("look for 1001", "look for 1001");
    }

    @Test
    void postsADraftTheOperatorApproves() {
        writeDraft(NOW);

        review.post(ID, OPERATOR);

        assertStatus(new Posted(REVIEW, REPLY));
        assertThat(x.calls).containsExactly("publish 1001: Yes.");
    }

    @Test
    void recordsTheApprovalBeforeItPosts() {
        writeDraft(NOW);
        x.beforePublishing = () -> assertStatus(new Approved(REVIEW));

        review.post(ID, OPERATOR);
    }

    @Test
    void keepsTheApprovalIfPostingFails() {
        writeDraft(NOW);
        x.problem = new ServiceUnavailableException("X", null);

        assertThatThrownBy(() -> review.post(ID, OPERATOR)).isSameAs(x.problem);

        assertStatus(new Approved(REVIEW));
        assertThat(review.open()).hasSize(1);
    }

    @Test
    void looksForTheReplyBeforeTryingAgain() {
        writeDraft(NOW);
        x.problem = new ServiceUnavailableException("X", null);
        assertThatThrownBy(() -> review.post(ID, OPERATOR)).isSameAs(x.problem);
        x.problem = null;
        x.calls.clear();

        x.existingReply = Optional.of(REPLY);
        review.post(ID, OPERATOR);

        assertThat(x.calls).as("the first try got through after all").containsExactly("look for 1001");
        assertStatus(new Posted(REVIEW, REPLY));
    }

    @Test
    void triesAgainIfThereIsNoReplyYet() {
        drafts.save(draft(NOW).approve(OPERATOR, NOW));

        review.post(ID, OPERATOR);

        assertThat(x.calls).containsExactly("look for 1001", "publish 1001: Yes.");
        assertStatus(new Posted(REVIEW, REPLY));
    }

    @Test
    void doesNothingWhenTheButtonIsPressedTwice() {
        writeDraft(NOW);

        review.post(ID, OPERATOR);
        review.post(ID, OPERATOR);

        assertThat(x.calls).containsExactly("publish 1001: Yes.");
    }

    @Test
    void neverPostsADeniedDraft() {
        writeDraft(NOW);
        review.deny(ID, OPERATOR);

        assertThatThrownBy(() -> review.post(ID, OPERATOR)).isInstanceOf(IllegalDraftTransitionException.class);

        assertStatus(new Denied(REVIEW));
        assertThat(x.calls).isEmpty();
    }

    @Test
    void neverPostsADraftThatIsTooOld() {
        writeDraft(NOW.minus(Duration.ofHours(48)));

        assertThatThrownBy(() -> review.post(ID, OPERATOR)).isInstanceOf(IllegalDraftTransitionException.class);

        assertStatus(new Expired(NOW));
        assertThat(x.calls).isEmpty();
    }

    @Test
    void withdrawsAnApprovedDraftOnlyIfItWasNotPostedAfterAll() {
        drafts.save(draft(NOW).approve(OPERATOR, NOW));
        review.deny(ID, OPERATOR);
        assertStatus(new Denied(REVIEW));

        drafts.save(draft(NOW).approve(OPERATOR, NOW));
        x.existingReply = Optional.of(REPLY);
        review.deny(ID, OPERATOR);
        assertStatus(new Posted(REVIEW, REPLY));
    }

    @Test
    void expiresOverdueDrafts() {
        writeDraft(NOW.minus(Duration.ofHours(48)));

        assertThat(review.open()).isEmpty();

        assertStatus(new Expired(NOW));
    }

    private void writeDraft(Instant at) {
        drafts.save(draft(at));
    }

    private static Draft draft(Instant at) {
        return Draft.write(ID, new PostId("1001"), new ReplyText("Yes."), List.of(), at);
    }

    private void assertStatus(Draft.Status status) {
        assertThat(drafts.find(ID).orElseThrow().status()).isEqualTo(status);
    }

    private static class FakeX implements ReplyPublisher {

        private final List<String> calls = new ArrayList<>();
        private Runnable beforePublishing = () -> {};
        private RuntimeException problem;
        private RuntimeException lookupFailure;
        private Optional<Reply> existingReply = Optional.empty();

        @Override
        public Reply publish(PostId mention, ReplyText text) {
            calls.add("publish " + mention.value() + ": " + text.value());
            beforePublishing.run();
            if (problem != null) {
                throw problem;
            }
            return REPLY;
        }

        @Override
        public Optional<Reply> findReplyTo(PostId mention, ReplyText expected) {
            calls.add("look for " + mention.value());
            if (lookupFailure != null) {
                throw lookupFailure;
            }
            return existingReply;
        }
    }
}
