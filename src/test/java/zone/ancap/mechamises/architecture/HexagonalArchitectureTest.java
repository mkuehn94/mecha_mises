package zone.ancap.mechamises.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * Proves that every architecture rule accepts well-formed code and rejects the mistake it exists to catch.
 *
 * <p>Each sub-package of {@code fixture} is a miniature application with its own bounded contexts.
 */
class HexagonalArchitectureTest {

    private static final String FIXTURES = "zone.ancap.mechamises.architecture.fixture";

    @Test
    void acceptsContextsThatFollowEveryRule() {
        assertThat(violates("wellformed", HexagonalArchitecture::domainDependsOnlyOnTheJdkAndItself))
                .isFalse();
        assertThat(violates("wellformed", HexagonalArchitecture::domainsOfDifferentContextsAreIndependent))
                .isFalse();
        assertThat(violates("wellformed", HexagonalArchitecture::applicationDoesNotDependOnAdapters))
                .isFalse();
        assertThat(violates("wellformed", HexagonalArchitecture::contextsAreFreeOfCycles))
                .isFalse();
    }

    @Test
    void rejectsADomainThatReliesOnTheFramework() {
        assertThat(violates("frameworkindomain", HexagonalArchitecture::domainDependsOnlyOnTheJdkAndItself))
                .isTrue();
    }

    @Test
    void rejectsADomainBuiltOnAnotherContextsDomain() {
        assertThat(violates("sharedmodel", HexagonalArchitecture::domainsOfDifferentContextsAreIndependent))
                .isTrue();
    }

    @Test
    void rejectsAUseCaseThatCallsAnAdapterDirectly() {
        assertThat(violates("adapterinusecase", HexagonalArchitecture::applicationDoesNotDependOnAdapters))
                .isTrue();
    }

    @Test
    void rejectsContextsThatNeedEachOther() {
        assertThat(violates("cycle", HexagonalArchitecture::contextsAreFreeOfCycles))
                .isTrue();
    }

    private static boolean violates(String fixtureName, Function<HexagonalArchitecture, ArchRule> rule) {
        String fixtureRoot = FIXTURES + "." + fixtureName;
        JavaClasses fixtureClasses = new ClassFileImporter().importPackages(fixtureRoot);
        return rule.apply(HexagonalArchitecture.of(fixtureRoot))
                .evaluate(fixtureClasses)
                .hasViolation();
    }
}
