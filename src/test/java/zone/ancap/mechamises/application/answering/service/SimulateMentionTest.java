package zone.ancap.mechamises.application.answering.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.answering.port.out.ProcessingSteps;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.domain.answering.Triage;

class SimulateMentionTest {
    private final FakeServices peers = new FakeServices();
    private final SimulateMention chat = new SimulateMention(
            new PrepareAnswer(new MentionScreening(peers, peers), new ReplyComposer(peers, peers, peers)),
            () -> new AnsweringSettings(new Triage(3, 2000), 300, 280, 3, Duration.ofHours(48)));

    @Test
    void manualAndAutomaticDeliveryUseSamePreparationAndIsolatedScope() {
        var mention = SimulateMention.mention("test", "me", "Was ist Inflation?", Optional.empty(), Optional.empty());
        peers.textsToWrite.add("Antwort");
        peers.textsToWrite.add("Antwort");
        var manual = chat.ask(mention, false, ProcessingSteps.SILENT);
        var auto = chat.ask(mention, true, ProcessingSteps.SILENT);
        assertThat(peers.languageSearched).isEqualTo(Language.GERMAN);
        assertThat(manual.text()).isEqualTo(auto.text()).isEqualTo(chat.checkedReply(" Antwort "));
        assertThat(manual.status()).isEqualTo("pending");
        assertThat(auto.status()).isEqualTo("answered");
        assertThat(peers.drafts).isEmpty();
        assertThat(QueryContext.TEST.isBound()).isFalse();
    }

    @Test
    void defaultsToEnglishAndKeepsBorderlineCasesForReview() {
        peers.sources = java.util.List.of();
        var mention = SimulateMention.mention(
                "test", "me", "@mecha_mises What is inflation?", Optional.empty(), Optional.empty());
        assertThat(mention.language()).isEqualTo(Language.ENGLISH);
        assertThat(chat.ask(mention, true, ProcessingSteps.SILENT).status()).isEqualTo("review");
        peers.serious = false;
        var shortText = SimulateMention.mention("test", "me", "?", Optional.of(Language.GERMAN), Optional.empty());
        assertThat(chat.ask(shortText, true, ProcessingSteps.SILENT).status()).isEqualTo("ignored");
    }

    @Test
    void answersAPostAboutSeveralThingsFromAllSearchesWithoutRepeatingPassages() {
        var secession = new Source("Secession", "Small states.");
        var defence = new Source("Defence", "Private protection.");
        peers.searches = List.of("secession", "defence");
        peers.sourcesBySearch.put("secession", List.of(secession, defence));
        peers.sourcesBySearch.put("defence", List.of(defence));
        peers.textsToWrite.add("Reply");
        var mention = SimulateMention.mention(
                "test", "me", "Secession, and who defends?", Optional.empty(), Optional.empty());

        assertThat(chat.ask(mention, true, ProcessingSteps.SILENT).sources()).containsExactly(secession, defence);
    }

    @Test
    void usesWhatItFoundIfTheWikiFailsDuringALaterSearch() {
        peers.searches = List.of("secession", "defence");
        peers.searchThatFails = "defence";
        peers.textsToWrite.add("Reply");
        var mention = SimulateMention.mention(
                "test", "me", "Secession, and who defends?", Optional.empty(), Optional.empty());

        assertThat(chat.ask(mention, true, ProcessingSteps.SILENT).status()).isEqualTo("answered");

        peers.searchThatFails = "secession";
        assertThatThrownBy(() -> chat.ask(mention, true, ProcessingSteps.SILENT))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void rejectsBlankQuestionsAndUnsafeEdits() {
        assertThatThrownBy(() -> SimulateMention.mention("test", "me", " ", Optional.empty(), Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> chat.checkedReply("example.com")).isInstanceOf(IllegalArgumentException.class);
    }
}
