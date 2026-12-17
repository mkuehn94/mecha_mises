package zone.ancap.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Proves that every architecture rule accepts well-formed code and rejects the mistake it exists to catch.
 *
 * <p>Each sub-package of {@code fixture} is a miniature application with its own bounded contexts.
 */
class HexagonalArchitectureTest {

    private static final String FIXTURES = "zone.ancap.architecture.fixture";

    private static final String VALID = FIXTURES + ".wellformed";
    private final HexagonalArchitecture layout = new HexagonalArchitecture(VALID);
    private final JavaClasses valid = new ClassFileImporter().importPackages(VALID);

    @Test
    void rejectsEmptyLayers() {
        for (String layer : new String[] {"domain", "application", "infrastructure"}) {
            JavaClasses incomplete =
                    valid.that(com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage(
                            VALID + "." + layer + ".."));
            assertThatThrownBy(() -> layout.checkLayout(incomplete))
                    .isInstanceOf(AssertionError.class)
                    .hasMessageContaining("Non-empty " + layer);
        }
    }

    @Test
    void rejectsClassesOutsideRoot() {
        JavaClasses wrong = new ClassFileImporter().importPackages(VALID, FIXTURES + ".cycle");
        assertThatThrownBy(() -> layout.checkLayout(wrong))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("ShipOrder");
    }

    @Test
    void forbidsExtraRootFilesAndDirectories(@TempDir Path temp) throws IOException {
        Files.createFile(temp.resolve("MechaMisesApplication.java"));
        Files.createDirectory(temp.resolve("domain"));
        Files.createDirectory(temp.resolve("application"));
        Files.createDirectory(temp.resolve("infrastructure"));
        layout.checkSourceRoot(temp);
        Path extra = Files.createFile(temp.resolve("Extra.java"));
        assertThatThrownBy(() -> layout.checkSourceRoot(temp))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("Extra.java");
        Files.delete(extra);
        Files.createDirectory(temp.resolve("extra"));
        assertThatThrownBy(() -> layout.checkSourceRoot(temp))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("extra");
    }

    @Test
    void acceptsContextsThatFollowEveryRule() {
        layout.checkLayout(valid);
        assertThat(violates("wellformed", HexagonalArchitecture::domainDependsOnlyOnTheJdkAndItself))
                .isFalse();
        assertThat(violates("wellformed", HexagonalArchitecture::domainsOfDifferentContextsAreIndependent))
                .isFalse();
        assertThat(violates("wellformed", HexagonalArchitecture::applicationUsesOnlyTheJdkAndInnerLayers))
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
        assertThat(violates("adapterinusecase", HexagonalArchitecture::applicationUsesOnlyTheJdkAndInnerLayers))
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
        return rule.apply(new HexagonalArchitecture(fixtureRoot))
                .evaluate(fixtureClasses)
                .hasViolation();
    }
}
