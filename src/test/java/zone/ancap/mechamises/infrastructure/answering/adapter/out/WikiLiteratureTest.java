package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.knowledge.port.out.Wiki;
import zone.ancap.mechamises.application.knowledge.service.FindPassages;
import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Source;
import zone.ancap.mechamises.domain.knowledge.SearchHit;
import zone.ancap.mechamises.domain.knowledge.WikiPage;

class WikiLiteratureTest {

    @Test
    void asksTheWikiInTheLanguageOfTheQuestion() {
        WikiLiterature literature = new WikiLiterature(Map.of(
                Language.GERMAN,
                        new FindPassages(wikiWithOnePage("Mindestlohn", "Kernidee", "Ein Verbot."), 3, Set.of()),
                Language.ENGLISH,
                        new FindPassages(wikiWithOnePage("Minimum wage", "Core idea", "A ban."), 3, Set.of())));

        assertThat(literature.find("Lohn", Language.GERMAN))
                .containsExactly(new Source("Mindestlohn: Kernidee", "Ein Verbot."));
        assertThat(literature.find("wage", Language.ENGLISH))
                .containsExactly(new Source("Minimum wage: Core idea", "A ban."));
    }

    @Test
    void reportsAWikiThatIsDownAsAnUnavailableService() {
        WikiLiterature literature =
                new WikiLiterature(Map.of(Language.GERMAN, new FindPassages(new BrokenWiki(), 3, Set.of())));

        assertThatThrownBy(() -> literature.find("Lohn", Language.GERMAN))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessage("Unavailable: wiki (GERMAN)");
    }

    @Test
    void continuesPollingWhileOneWikiStillWorks() {
        FindPassages working = new FindPassages(wikiWithOnePage("a", "b", "c"), 3, Set.of());
        FindPassages broken = new FindPassages(new BrokenWiki(), 3, Set.of());

        assertThatCode(new WikiLiterature(Map.of(Language.GERMAN, working))::checkAvailable)
                .doesNotThrowAnyException();
        assertThat(new WikiLiterature(Map.of(Language.GERMAN, working, Language.ENGLISH, broken)).checkAvailable())
                .containsExactly(Language.GERMAN);
        assertThatThrownBy(
                        new WikiLiterature(Map.of(Language.GERMAN, broken, Language.ENGLISH, broken))::checkAvailable)
                .isInstanceOf(ServiceUnavailableException.class);
        assertThatThrownBy(new WikiLiterature(Map.of(Language.ENGLISH, broken))::checkAvailable)
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessage("Unavailable: wiki (ENGLISH)");
    }

    @Test
    void namesOnlyThePageForItsIntroduction() {
        WikiLiterature literature = new WikiLiterature(
                Map.of(Language.ENGLISH, new FindPassages(wikiWithOnePage("Minimum wage", "", "x"), 3, Set.of())));

        assertThat(literature.find("wage", Language.ENGLISH))
                .extracting(Source::title)
                .containsExactly("Minimum wage");
    }

    private static Wiki wikiWithOnePage(String title, String heading, String text) {
        return new Wiki() {
            @Override
            public void checkAvailable() {}

            @Override
            public List<SearchHit> search(String searchTerms, int maxHits) {
                return List.of(new SearchHit("page.md", title, heading, "a snippet"));
            }

            @Override
            public WikiPage page(String path) {
                return new WikiPage("## " + heading + "\n\n" + text);
            }
        };
    }

    private static class BrokenWiki implements Wiki {

        @Override
        public void checkAvailable() {
            throw new WikiUnavailableException("down");
        }

        @Override
        public List<SearchHit> search(String searchTerms, int maxHits) {
            throw new WikiUnavailableException("down");
        }

        @Override
        public WikiPage page(String path) {
            throw new WikiUnavailableException("down");
        }
    }
}
