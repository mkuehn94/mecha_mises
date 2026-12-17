package zone.ancap.mechamises.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WikiPageTest {

    private static final WikiPage PAGE = new WikiPage("""
            ---
            title: Minimum wage
            ---

            # Minimum wage

            A legal floor for wages.

            ## Core idea

            It is a [[Price control]] on labor, opposed by [[rejected_by::Murray Rothbard]].

            Nobody gains a job ([[Unemployment|joblessness]]).

            ## Whom it hits

            The least productive.
            """);

    @Test
    void findsASectionAndTurnsWikiLinksIntoPlainText() {
        assertThat(PAGE.section("Core idea")).contains("""
                It is a Price control on labor, opposed by Murray Rothbard.

                Nobody gains a job (joblessness).""");
    }

    @Test
    void findsTheIntroductionUnderThePageTitle() {
        assertThat(PAGE.section("Minimum wage")).contains("A legal floor for wages.");
    }

    @Test
    void findsTheLastSection() {
        assertThat(PAGE.section("Whom it hits")).contains("The least productive.");
    }

    @Test
    void findsNothingUnderAnUnknownHeading() {
        assertThat(PAGE.section("History")).isEmpty();
    }
}
