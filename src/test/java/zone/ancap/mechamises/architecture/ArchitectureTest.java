package zone.ancap.mechamises.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/** Holds the production code to the rules of {@link HexagonalArchitecture}. A wrong import fails the build. */
class ArchitectureTest {

    private static final String ROOT_PACKAGE = "zone.ancap.mechamises";

    private static final JavaClasses PRODUCTION_CODE = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT_PACKAGE);

    private final HexagonalArchitecture architecture = HexagonalArchitecture.of(ROOT_PACKAGE);

    @Test
    void domainDependsOnlyOnTheJdkAndItself() {
        architecture.domainDependsOnlyOnTheJdkAndItself().check(PRODUCTION_CODE);
    }

    @Test
    void domainsOfDifferentContextsAreIndependent() {
        architecture.domainsOfDifferentContextsAreIndependent().check(PRODUCTION_CODE);
    }

    @Test
    void applicationDoesNotDependOnAdapters() {
        architecture.applicationDoesNotDependOnAdapters().check(PRODUCTION_CODE);
    }

    @Test
    void contextsAreFreeOfCycles() {
        architecture.contextsAreFreeOfCycles().check(PRODUCTION_CODE);
    }
}
