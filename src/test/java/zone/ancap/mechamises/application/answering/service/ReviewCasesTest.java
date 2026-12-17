package zone.ancap.mechamises.application.answering.service;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.answering.port.in.*;
import zone.ancap.mechamises.application.answering.port.out.Cases;
import zone.ancap.mechamises.domain.answering.*;
import zone.ancap.mechamises.domain.answering.ReviewCase.*;

class ReviewCasesTest implements Cases, Operations {
    static final Instant NOW = Instant.parse("2026-01-02T00:00:00Z");
    static final IgnoreReason REASON = IgnoreReason.NO_SOURCE_FOUND;
    Instant created = NOW.minusSeconds(10);
    final List<Draft> sent = new ArrayList<>();
    final List<Event> history = new ArrayList<>();
    boolean auto = true, stopped, allow = true, offline, switchMode;
    BigDecimal cost = BigDecimal.ONE, spent = BigDecimal.ZERO;
    String answer = "Reply";
    Draft draft;
    int calls;
    final ReviewCases service = new ReviewCases(
            this,
            (item, policy) -> {
                calls++;
                if (offline) throw new IllegalStateException();
                if (switchMode) auto = false;
                return new Evaluation("model", answer, "supports", cost, List.of(new Source("book", "evidence")), true);
            },
            this,
            () -> new AnsweringSettings(new Triage(1, 100), 100, 280, 2, Duration.ofHours(1)),
            () -> List.of(new Gauge("budget", BigDecimal.ZERO, BigDecimal.ONE, Optional.empty())),
            (version, draft) -> sent.add(draft),
            Clock.fixed(NOW, ZoneOffset.UTC));

    public RunPolicy current() {
        return new RunPolicy("a", 1, true, stopped, auto, 60, 120, 5, 1, 24, 1);
    }

    public void stop(String actor) {
        stopped = true;
    }

    public void change(RunPolicy mode, String actor) {
        auto = mode.automatic();
    }

    public ReviewCase get(String id) {
        return new ReviewCase(
                "a",
                "12",
                "question",
                "parent",
                REASON,
                "detail",
                created,
                NOW,
                history.size(),
                history.isEmpty() ? Owner.HUMAN : history.getLast().owner(),
                "");
    }

    public List<ReviewCase> open() {
        return List.of(get("12"));
    }

    public List<Event> history(String id) {
        return history;
    }

    public Policy policy(IgnoreReason reason) {
        return new Policy("a", reason, 1, true, allow, BigDecimal.ONE, "prompt", Instant.EPOCH);
    }

    public void configure(Policy rule, String actor) {
        allow = rule.allowPublish();
    }

    public BigDecimal spent(IgnoreReason reason) {
        return spent;
    }

    public void transition(ReviewCase old, Event next, Draft draft) {
        this.draft = draft;
        history.add(next);
    }

    private void act(Action action) {
        service.act(new Command("a", "12", history.size(), action, "manual"), "operator");
    }

    @Test
    void automaticallyPublishesOnlyOnceWithExplicitOptIn() {
        service.next();
        service.next();
        assertThat(calls).isOne();
        assertThat(sent).containsExactly(draft);
        assertThat(history.getLast().evidence()).contains("evidence");
    }

    @Test
    void noOptInMeansAPendingDraft() {
        allow = false;
        service.next();
        assertThat(draft).isNotNull();
        assertThat(sent).isEmpty();
    }

    @Test
    void unknownCostsNeverTriggerAutoPublication() {
        cost = BigDecimal.ZERO;
        service.next();
        assertThat(sent).isEmpty();
    }

    @Test
    void noAutomaticWorkInManualModeOrAtAgeLimit() {
        auto = false;
        service.next();
        auto = true;
        created = NOW.minus(Duration.ofHours(24));
        service.next();
        assertThatThrownBy(() -> act(Action.MODEL)).isInstanceOf(IllegalArgumentException.class);
        assertThat(history).isEmpty();
    }

    @Test
    void manualReviewNeverPostsDirectly() {
        act(Action.MODEL);
        assertThat(draft.text().value()).isEqualTo("Reply");
        assertThat(sent).isEmpty();
    }

    @Test
    void operatorCanStopTheBotAndStillHandleCases() {
        stopped = true;
        service.next();
        assertThatThrownBy(() -> act(Action.MODEL)).isInstanceOf(IllegalArgumentException.class);
        act(Action.TAKE);
        assertThat(history.getLast().owner()).isEqualTo(Owner.HUMAN);
        act(Action.DRAFT);
        assertThat(draft.text().value()).isEqualTo("manual");
        assertThat(sent).isEmpty();
    }

    @Test
    void manualTakeoverPreventsAutoProcessing() {
        act(Action.TAKE);
        service.next();
        assertThat(calls).isZero();
        act(Action.DENY);
        assertThat(history.getLast().owner()).isEqualTo(Owner.DENIED);
    }

    @Test
    void staleOrCrossAccountDecisionsFail() {
        for (var cmd : List.of(new Command("b", "12", 0, Action.TAKE, ""), new Command("a", "12", 2, Action.DENY, "")))
            assertThatThrownBy(() -> service.act(cmd, "admin")).isInstanceOf(ConcurrentModificationException.class);
    }

    @Test
    void failureDoesNotTriggerMoreAttempts() {
        offline = true;
        service.next();
        service.next();
        assertThat(calls).isOne();
        assertThat(history.getLast().explanation()).isEqualTo("UNAVAILABLE");
    }

    @Test
    void budgetStopsReview() {
        spent = BigDecimal.ONE;
        service.next();
        assertThat(calls).isZero();
        assertThat(history.getLast().explanation()).isEqualTo("LIMIT_REACHED");
    }

    @Test
    void invalidTextRequiresHumanIntervention() {
        answer = "https://invalid.example";
        service.next();
        assertThat(history.getLast().owner()).isEqualTo(Owner.HUMAN);
        assertThat(sent).isEmpty();
    }

    @Test
    void changingModeDuringReviewPreventsPublication() {
        switchMode = true;
        service.next();
        assertThat(sent).isEmpty();
    }
}
