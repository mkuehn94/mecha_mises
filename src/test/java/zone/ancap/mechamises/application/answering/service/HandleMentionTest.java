package zone.ancap.mechamises.application.answering.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.logging.Formatter;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.StreamHandler;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.ParentPost;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.PostText;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Triage;

class HandleMentionTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final PostId MENTION_ID = new PostId("1001");
    private static final AuthorId AUTHOR = new AuthorId("42");
    private static final AnsweringSettings SETTINGS =
            new AnsweringSettings(new Triage(3, 100), 20, 40, 3, Duration.ofHours(48));

    private static final String GOOD_REPLY = "Yes. See Rothbard, Power and Market.";
    private static final String REPLY_WITH_LINK = "Yes, see mises.org";
    private static final String REPLY_TOO_LONG = "Yes, ".repeat(10);

    private final FakeServices services = new FakeServices();
    private final HandleMention handleMention = new HandleMention(
            new MentionScreening(services, services),
            new ReplyComposer(services, services, services),
            services,
            services,
            services,
            () -> SETTINGS,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void manualProposalRechecksScreeningAndLeavesStorageToTheCaller() {
        services.textsToWrite.add(GOOD_REPLY);
        var proposal = handleMention.propose(question());
        assertThat(proposal.text().value()).isEqualTo(GOOD_REPLY);
        assertThat(proposal.sources()).isEqualTo(services.sources);
        services.limitReached = Optional.of("INFERENCE_BUDGET");
        assertThatThrownBy(() -> handleMention.propose(question())).hasMessage("INFERENCE_BUDGET");
        services.limitReached = Optional.empty();
        services.sources = List.of();
        assertThatThrownBy(() -> handleMention.propose(question())).hasMessage("NO_SOURCE_FOUND");
        assertThat(services.drafts).isEmpty();
        assertThat(services.ignored).isEmpty();
    }

    @Test
    void draftsAReplyForReview() {
        services.textsToWrite.add(GOOD_REPLY);

        handleMention.handle(question());

        assertThat(services.drafts).singleElement().satisfies(draft -> {
            assertThat(draft.mention()).isEqualTo(MENTION_ID);
            assertThat(draft.text()).isEqualTo(new ReplyText(GOOD_REPLY));
            assertThat(draft.sources()).isEqualTo(services.sources);
            assertThat(draft.writtenAt()).isEqualTo(NOW);
            assertThat(draft.status()).isEqualTo(new Draft.Status.Pending());
        });
        assertThat(services.ignored).isEmpty();
    }

    @Test
    void searchesTheLiteratureInTheLanguageOfTheQuestion() {
        services.textsToWrite.add("Ja. Siehe Rothbard.");

        handleMention.handle(mention("@mecha_mises ist Steuer Raub?", Language.GERMAN, Optional.empty()));

        assertThat(services.languageSearched).isEqualTo(Language.GERMAN);
    }

    @Test
    void doesNotSpendMoneyOnClassifyingAnOrdinaryQuestion() {
        services.textsToWrite.add(GOOD_REPLY);

        handleMention.handle(question());

        assertThat(services.paidCalls).containsExactly("find search terms", "write");
    }

    @Test
    void handlesEachMentionOnlyOnce() {
        services.textsToWrite.add(GOOD_REPLY);
        Mention bareTag = new Mention(
                new PostId("1002"), AUTHOR, new PostText("@mecha_mises"), Language.ENGLISH, Optional.empty(), true);

        handleMention.handle(question());
        handleMention.handle(question());
        handleMention.handle(bareTag);
        handleMention.handle(bareTag);

        assertThat(services.drafts).hasSize(1);
        assertThat(services.ignored).hasSize(1);
        assertThat(services.paidCalls).containsExactly("find search terms", "write");
    }

    @Test
    void ignoresABareTagForFree() {
        handleMention.handle(mention("@mecha_mises"));

        assertIgnored(IgnoreReason.NOTHING_ASKED, "The mention contains no words");
        assertThat(services.paidCalls).isEmpty();
    }

    @Test
    void ignoresAutomaticallyInsertedTagsBeforeAnyPaidWork() {
        Mention automatic = new Mention(
                MENTION_ID,
                AUTHOR,
                new PostText("@mecha_mises is tax theft?"),
                Language.ENGLISH,
                Optional.empty(),
                false);

        handleMention.handle(automatic);

        assertIgnored(IgnoreReason.NOT_ADDRESSED, "X added the tag by itself, the author did not type it");
        assertThat(services.paidCalls).isEmpty();
        assertThat(services.failedTries).isEmpty();
    }

    @Test
    void spendsNothingOnceALimitIsReached() {
        services.limitReached = Optional.of("DRAFTS_PER_HOUR");

        handleMention.handle(mention("@mecha_mises fart"));

        assertThat(services.deferred).containsExactly("DRAFTS_PER_HOUR");
        assertThat(services.ignored).isEmpty();
        assertThat(services.failedTries).isEmpty();
        assertThat(services.paidCalls).isEmpty();
    }

    @Test
    void ignoresASuspiciousMentionThatIsNotSerious() {
        services.serious = false;

        handleMention.handle(mention("@mecha_mises fart"));

        assertIgnored(IgnoreReason.NOT_SERIOUS, "Judged by its opening: @mecha_mises fart");
        assertThat(services.paidCalls).containsExactly("classify");
    }

    @Test
    void answersASuspiciousMentionThatIsSerious() {
        services.textsToWrite.add(GOOD_REPLY);

        handleMention.handle(mention("@mecha_mises why taxes?"));

        assertThat(services.paidCalls).containsExactly("classify", "find search terms", "write");
        assertThat(services.drafts).hasSize(1);
    }

    @Test
    void judgesALongMentionByItsOpeningAndReadsNoMoreThanTheMaximum() {
        services.textsToWrite.add(GOOD_REPLY);
        Optional<ParentPost> longParent =
                Optional.of(new ParentPost(new PostId("1000"), new PostText("p".repeat(500))));

        handleMention.handle(mention("is tax theft? ".repeat(50), Language.ENGLISH, longParent));

        assertThat(services.questionsClassified).singleElement().satisfies(opening -> {
            assertThat(opening.text().length()).isEqualTo(20);
            assertThat(opening.context().orElseThrow().length()).isEqualTo(20);
        });
        assertThat(services.questionsAnswered).singleElement().satisfies(question -> {
            assertThat(question.text().length()).isEqualTo(100);
            assertThat(question.context().orElseThrow().length()).isEqualTo(100);
        });
    }

    @Test
    void doesNotAnswerWithoutASource() {
        services.sources = List.of();

        handleMention.handle(question());

        assertIgnored(IgnoreReason.NO_SOURCE_FOUND, "Searched for: taxation theft");
        assertThat(services.paidCalls).containsExactly("find search terms");
    }

    @Test
    void doesNotAnswerWhenTheSourcesMissTheQuestion() {
        services.sourcesAnswerTheQuestion = false;

        handleMention.handle(question());

        assertIgnored(
                IgnoreReason.NO_SOURCE_FOUND, "The sources do not answer the question. Searched for: taxation theft");
        assertThat(services.paidCalls).containsExactly("find search terms", "write");
    }

    @Test
    void asksOnceForABetterReplyAndRaisesTheAlarm() {
        services.textsToWrite.addAll(List.of(REPLY_WITH_LINK, GOOD_REPLY));

        String output = handleAndCaptureLog(ReplyComposer.class);

        assertThat(services.problemsReported)
                .containsExactly("A reply must not contain a link; name the source in words instead");
        assertThat(services.drafts)
                .singleElement()
                .satisfies(draft -> assertThat(draft.text()).isEqualTo(new ReplyText(GOOD_REPLY)));
        assertThat(output).contains("SEVERE", "CRITICAL", "must not contain a link", REPLY_WITH_LINK);
    }

    @Test
    void givesUpWhenTheSecondReplyIsUnacceptableToo() {
        services.textsToWrite.addAll(List.of(REPLY_WITH_LINK, REPLY_TOO_LONG));

        handleMention.handle(question());

        assertThat(services.drafts).isEmpty();
        assertThat(services.paidCalls).containsExactly("find search terms", "write", "rewrite");
        assertIgnored(IgnoreReason.NO_ACCEPTABLE_REPLY, "The reply has 49 characters, but at most 40 are allowed");
    }

    @Test
    void givesUpOnAMentionThatKeepsFailing() {
        services.modelIsDown = true;

        assertUnavailable();
        assertUnavailable();
        assertThat(services.ignored).isEmpty();

        assertUnavailable();
        assertIgnored(IgnoreReason.GAVE_UP, "Failed 3 times. The last problem: Unavailable: model");
    }

    @Test
    void logsWhyAMentionWasIgnored() {
        services.sources = List.of();

        String output = handleAndCaptureLog(HandleMention.class);

        assertThat(output).contains("1001", "NO_SOURCE_FOUND", "taxation theft");
    }

    private String handleAndCaptureLog(Class<?> source) {
        Logger logger = Logger.getLogger(source.getName());
        var output = new ByteArrayOutputStream();
        var handler = new StreamHandler(output, new Formatter() {
            @Override
            public String format(LogRecord record) {
                return record.getLevel().getName() + " " + formatMessage(record);
            }
        });
        logger.addHandler(handler);
        try {
            handleMention.handle(question());
        } finally {
            logger.removeHandler(handler);
            handler.close();
        }
        return output.toString();
    }

    private void assertUnavailable() {
        assertThatThrownBy(() -> handleMention.handle(question())).isInstanceOf(ServiceUnavailableException.class);
    }

    private void assertIgnored(IgnoreReason reason, String detail) {
        assertThat(services.ignored).containsExactly(new IgnoredMention(MENTION_ID, AUTHOR, reason, detail, NOW));
        assertThat(services.drafts).isEmpty();
    }

    private static Mention question() {
        return mention("@mecha_mises is tax theft?");
    }

    private static Mention mention(String text) {
        return mention(text, Language.ENGLISH, Optional.empty());
    }

    private static Mention mention(String text, Language language, Optional<ParentPost> parent) {
        return new Mention(MENTION_ID, AUTHOR, new PostText(text), language, parent, true);
    }
}
