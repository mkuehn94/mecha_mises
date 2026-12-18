package zone.ancap.mechamises.application.knowledge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.knowledge.port.out.Wiki;
import zone.ancap.mechamises.domain.knowledge.Passage;
import zone.ancap.mechamises.domain.knowledge.SearchHit;
import zone.ancap.mechamises.domain.knowledge.WikiPage;

class FindPassagesTest {

    private static final String PATH = "concepts/minimum-wage.md";

    private final FakeWiki wiki = new FakeWiki();
    private final FindPassages findPassages = new FindPassages(wiki, 3, Set.of("Sources"));

    @Test
    void readsTheWholeSectionBehindEachHit() {
        wiki.hits = List.of(hit("Core idea"), hit("Whom it hits"));

        assertThat(findPassages.matching("minimum wage"))
                .containsExactly(
                        new Passage("Minimum wage", "Core idea", "A price control on labor."),
                        new Passage("Minimum wage", "Whom it hits", "The least productive."));
    }

    @Test
    void fetchesAPageOnlyOnceForSeveralHits() {
        wiki.hits = List.of(hit("Core idea"), hit("Whom it hits"));

        findPassages.matching("minimum wage");

        assertThat(wiki.pagesFetched).containsExactly(PATH);
    }

    @Test
    void fallsBackToTheSnippetWhenTheSectionIsNotFound() {
        wiki.hits = List.of(hit("Renamed heading"));

        assertThat(findPassages.matching("minimum wage"))
                .containsExactly(new Passage("Minimum wage", "Renamed heading", "a snippet"));
    }

    @Test
    void readsTheIntroductionWhenAHitHasNoHeading() {
        wiki.hits = List.of(hit(""));

        assertThat(findPassages.matching("minimum wage"))
                .containsExactly(new Passage("Minimum wage", "", "A legal floor."));
    }

    @Test
    void replacesIgnoredSectionsWithTheNextBestHits() {
        wiki.hits = List.of(hit("Sources"), hit("Sources"), hit("Core idea"), hit("Whom it hits"));

        assertThat(findPassages.matching("minimum wage"))
                .extracting(Passage::heading)
                .containsExactly("Core idea", "Whom it hits");
    }

    @Test
    void returnsNoMorePassagesThanAllowed() {
        wiki.hits = List.of(hit("Core idea"), hit("Whom it hits"), hit("Core idea"), hit("Whom it hits"));

        assertThat(findPassages.matching("minimum wage")).hasSize(3);
    }

    @Test
    void findsNothingWhenTheWikiHasNoHits() {
        assertThat(findPassages.matching("qqzzxxy")).isEmpty();
    }

    @Test
    void checksAvailabilityWithoutFetchingContent() {
        Wiki remote = mock(Wiki.class);
        var failure = new WikiUnavailableException("offline", new IOException());
        doThrow(failure).when(remote).checkAvailable();

        var search = new FindPassages(remote, 3, Set.of());
        assertThatThrownBy(search::checkAvailable).isSameAs(failure);
        verify(remote).checkAvailable();
        verifyNoMoreInteractions(remote);
    }

    @Test
    void doesNotReadFilteredOrExcessPages() {
        Wiki remote = mock(Wiki.class);
        when(remote.search("labor", 4))
                .thenReturn(List.of(
                        new SearchHit("ignored", "Index", "Sources", "source"),
                        hit("Core idea"),
                        new SearchHit("excess", "Other page", "More", "extra")));
        when(remote.page(PATH)).thenReturn(new WikiPage("# Minimum wage\n## Core idea\nA floor."));
        var search = new FindPassages(remote, 1, Set.of("Sources"));

        assertThat(search.matching("labor")).containsExactly(new Passage("Minimum wage", "Core idea", "A floor."));
        verify(remote).search("labor", 4);
        verify(remote).page(PATH);
        verifyNoMoreInteractions(remote);
    }

    @Test
    void doesNotSilentlyReplaceAnUnavailablePageWithASnippet() {
        Wiki remote = mock(Wiki.class);
        var failure = new WikiUnavailableException("offline");
        when(remote.search("labor", 4)).thenReturn(List.of(hit("Core idea")));
        when(remote.page(PATH)).thenThrow(failure);
        var search = new FindPassages(remote, 1, Set.of());

        assertThatThrownBy(() -> search.matching("labor")).isSameAs(failure);
    }

    @Test
    void restartsTheSearchOnTheBackupOnlyForTemporaryOutages() {
        Wiki primary = mock(Wiki.class);
        var secondary = new FindPassages.Selection(wiki, 1, Set.of());
        var search = new FindPassages(
                () -> new FindPassages.Selection(primary, 2, Set.of(), () -> java.util.Optional.of(secondary)));
        wiki.hits = List.of(hit("Core idea"));
        when(primary.search("labor", 8)).thenReturn(List.of(new SearchHit("primary.md", "Title", "Section", "text")));
        when(primary.page("primary.md")).thenThrow(new WikiUnavailableException.Temporary("timeout"));
        assertThat(search.matching("labor")).extracting(Passage::text).containsExactly("A price control on labor.");
        assertThat(wiki.pagesFetched).containsExactly(PATH);
        assertThat(search.matching("absent")).isEmpty();
        when(primary.search("restricted", 8)).thenThrow(new WikiUnavailableException("unauthorized"));
        assertThatThrownBy(() -> search.matching("restricted")).hasMessage("unauthorized");
        assertThat(wiki.pagesFetched).containsExactly(PATH);
    }

    @Test
    void checksAvailabilityOnTheBackupOnce() {
        Wiki first = mock(Wiki.class), second = mock(Wiki.class);
        var failure = new WikiUnavailableException.Temporary("offline");
        doThrow(failure).when(first).checkAvailable();
        doThrow(failure).when(second).checkAvailable();
        var secondary = new FindPassages.Selection(second, 1, Set.of());
        var search = new FindPassages(
                () -> new FindPassages.Selection(first, 1, Set.of(), () -> java.util.Optional.of(secondary)));
        assertThatThrownBy(search::checkAvailable).isSameAs(failure);
        verify(second).checkAvailable();
        assertThatThrownBy(new FindPassages(first, 1, Set.of())::checkAvailable).isSameAs(failure);
    }

    private static SearchHit hit(String heading) {
        return new SearchHit(PATH, "Minimum wage", heading, "a snippet");
    }

    private static class FakeWiki implements Wiki {

        @Override
        public void checkAvailable() {}

        private List<SearchHit> hits = List.of();
        private final List<String> pagesFetched = new ArrayList<>();

        @Override
        public List<SearchHit> search(String searchTerms, int maxHits) {
            return hits.stream().limit(maxHits).toList();
        }

        @Override
        public WikiPage page(String path) {
            pagesFetched.add(path);
            return new WikiPage(
                    "# Minimum wage\n\nA legal floor.\n\n## Core idea\n\nA price control on labor.\n\n## Whom it hits\n\nThe least productive.\n");
        }
    }
}
