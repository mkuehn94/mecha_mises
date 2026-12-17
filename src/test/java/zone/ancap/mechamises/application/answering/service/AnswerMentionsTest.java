package zone.ancap.mechamises.application.answering.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.answering.port.out.Inbox;
import zone.ancap.mechamises.application.answering.port.out.MentionSource;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.PostText;
import zone.ancap.mechamises.domain.answering.Triage;

class AnswerMentionsTest {

    private final FakeServices services = new FakeServices();
    private final FakeX x = new FakeX();
    private final FakeInbox inbox = new FakeInbox();
    private boolean mayRead = true;

    private final AnswerMentions answerMentions = new AnswerMentions(
            x,
            inbox,
            () -> mayRead,
            services,
            new HandleMention(
                    new MentionScreening(services, services),
                    new ReplyComposer(services, services, services),
                    services,
                    services,
                    services,
                    () -> new AnsweringSettings(new Triage(3, 100), 20, 40, 3, Duration.ofHours(48)),
                    Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC)));

    @Test
    void defersOnlyOnceAndResumesWhenAllowed() {
        inbox.mentions.add(question("1"));
        services.limitReached = Optional.of("DRAFTS_PER_HOUR");
        answerMentions.run();
        assertThat(services.deferred).containsExactly("DRAFTS_PER_HOUR");
        services.limitReached = Optional.empty();
        services.textsToWrite.add("Ready");
        answerMentions.run();
        assertThat(mentionsWithDraft()).containsExactly("1");
    }

    @Test
    void skipsPaidCallsForUnavailableLanguageAndRecoversNextRound() {
        inbox.mentions.addAll(List.of(question("1"), german()));
        services.available.remove(Language.ENGLISH);
        services.textsToWrite.add("Ja");
        answerMentions.run();
        assertThat(services.deferred).containsExactly("WIKI_UNAVAILABLE_ENGLISH");
        assertThat(mentionsWithDraft()).containsExactly("3");
        assertThat(services.paidCalls).containsExactly("find search terms", "write");
        services.available.add(Language.ENGLISH);
        services.textsToWrite.add("Yes");
        answerMentions.run();
        assertThat(mentionsWithDraft()).containsExactly("3", "1");
    }

    @Test
    void isolatesAnOutageThatStartedAfterTheProbe() {
        inbox.mentions.addAll(List.of(question("1"), question("2"), german()));
        services.failsDuringSearch = Language.ENGLISH;
        services.textsToWrite.add("Ja");
        answerMentions.run();
        assertThat(services.deferred).hasSize(2);
        assertThat(services.paidCalls).containsExactly("find search terms", "find search terms", "write");
        assertThat(services.failedTries).isEmpty();
        assertThat(mentionsWithDraft()).containsExactly("3");
    }

    @Test
    void stopsReadingWhenTheRemainingWikiFails() {
        services.available.remove(Language.GERMAN);
        services.failsDuringSearch = Language.ENGLISH;
        inbox.mentions.add(question("1"));
        answerMentions.run();
        assertThat(x.requests).isEmpty();
    }

    private Mention german() {
        return new Mention(
                new PostId("3"),
                new AuthorId("42"),
                new PostText("@mecha_mises sind Steuern Diebstahl?"),
                Language.GERMAN,
                Optional.empty(),
                true);
    }

    @Test
    void answersNewMentions() {
        x.posts.addAll(List.of(question("1"), question("2")));
        services.textsToWrite.addAll(List.of("One.", "Two."));

        answerMentions.run();

        assertThat(mentionsWithDraft()).containsExactly("1", "2");
    }

    @Test
    void asksXOnlyForWhatIsNew() {
        x.posts.add(question("1"));
        services.textsToWrite.add("One.");

        answerMentions.run();
        answerMentions.run();

        assertThat(x.requests).containsExactly(Optional.empty(), Optional.of(new PostId("1")));
    }

    @Test
    void spendsNothingWhileTheWikiIsDown() {
        inbox.mentions.add(question("1"));
        services.wikiIsDown = true;

        assertThatThrownBy(answerMentions::run).isInstanceOf(ServiceUnavailableException.class);

        assertThat(x.requests).isEmpty();
        assertThat(services.paidCalls).isEmpty();
    }

    @Test
    void catchesUpAfterAnOutageWithoutReadingAMentionTwice() {
        x.posts.add(question("1"));
        services.textsToWrite.add("One.");
        services.modelIsDown = true;

        assertThatThrownBy(answerMentions::run).isInstanceOf(ServiceUnavailableException.class);
        assertThatThrownBy(answerMentions::run).isInstanceOf(ServiceUnavailableException.class);
        assertThat(x.requests).as("X is not asked while the model is down").hasSize(1);

        services.modelIsDown = false;
        answerMentions.run();

        assertThat(mentionsWithDraft()).containsExactly("1");
        assertThat(x.requests).last().isEqualTo(Optional.of(new PostId("1")));
    }

    @Test
    void movesOnAfterGivingUpOnAMention() {
        x.posts.add(question("1"));
        services.modelIsDown = true;
        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(answerMentions::run).isInstanceOf(ServiceUnavailableException.class);
        }

        answerMentions.run();

        assertThat(services.ignored).hasSize(1);
        assertThat(x.requests).hasSize(2);
    }

    @Test
    void doesNotReadFromXOnceTheBudgetIsSpent() {
        mayRead = false;

        answerMentions.run();

        assertThat(x.requests).isEmpty();
    }

    @Test
    void waitsUntilAnAccountIsConnected() {
        x.connected = false;
        services.wikiIsDown = true;

        answerMentions.run();

        assertThat(x.requests).isEmpty();
    }

    private List<String> mentionsWithDraft() {
        return services.drafts.stream().map(Draft::mention).map(PostId::value).toList();
    }

    private static Mention question(String id) {
        return new Mention(
                new PostId(id),
                new AuthorId("42"),
                new PostText("@mecha_mises is tax theft?"),
                Language.ENGLISH,
                Optional.empty(),
                true);
    }

    private class FakeX implements MentionSource {

        private final List<Mention> posts = new ArrayList<>();
        private final List<Optional<PostId>> requests = new ArrayList<>();
        private boolean connected = true;

        @Override
        public boolean isConnected() {
            return connected;
        }

        @Override
        public void fetch() {
            var newestKnown = inbox.newest();
            requests.add(newestKnown);
            if (newestKnown.isEmpty()) inbox.addAll(posts);
        }
    }

    private class FakeInbox implements Inbox {

        private final List<Mention> mentions = new ArrayList<>();

        @Override
        public void addAll(Collection<Mention> newMentions) {
            mentions.addAll(newMentions);
        }

        @Override
        public Optional<PostId> newest() {
            return mentions.isEmpty()
                    ? Optional.empty()
                    : Optional.of(mentions.getLast().id());
        }

        @Override
        public Optional<Mention> find(PostId id) {
            return mentions.stream().filter(mention -> mention.id().equals(id)).findFirst();
        }

        @Override
        public List<Mention> waiting() {
            return mentions.stream()
                    .filter(mention -> !services.existsFor(mention.id()) && !services.contains(mention.id()))
                    .toList();
        }
    }
}
