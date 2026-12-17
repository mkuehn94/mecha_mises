package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import zone.ancap.mechamises.application.knowledge.service.FindPassages;

/** Asks the real wikis. Runs only on request: {@code LIVE_TESTS=true mvn test -Dtest=WikiLiveTest} */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "LIVE_TESTS", matches = "true")
class WikiLiveTest {

    @Autowired
    @Qualifier("germanPassages")
    private FindPassages germanPassages;

    @Autowired
    @Qualifier("englishPassages")
    private FindPassages englishPassages;

    @Test
    void findsPassagesInBothLanguages() {
        assertThat(germanPassages.matching("Mindestlohn Arbeitslosigkeit"))
                .isNotEmpty()
                .allSatisfy(passage ->
                        assertThat(passage.text()).hasSizeGreaterThan(300).doesNotContain("[["));
        assertThat(englishPassages.matching("minimum wage unemployment"))
                .isNotEmpty()
                .allSatisfy(passage ->
                        assertThat(passage.text()).hasSizeGreaterThan(300).doesNotContain("[["));
    }
}
