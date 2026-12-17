package zone.ancap.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

    private static final String ROOT_PACKAGE = "zone.ancap.mechamises";

    // Import every compiled production class, including classes outside the designated root.
    private static final JavaClasses PRODUCTION_CODE = new ClassFileImporter().importPath("target/classes");
    private final HexagonalArchitecture architecture = new HexagonalArchitecture(ROOT_PACKAGE);

    @Test
    void onlyBootstrapAndThreeLayers() throws IOException {
        architecture.checkSourceRoot(Path.of("src/main/java", ROOT_PACKAGE.replace('.', '/')));
        architecture.checkLayout(PRODUCTION_CODE);
    }

    @Test
    void domainDependsOnlyOnTheJdkAndItself() {
        architecture.domainDependsOnlyOnTheJdkAndItself().check(PRODUCTION_CODE);
    }

    @Test
    void domainsOfDifferentContextsAreIndependent() {
        architecture.domainsOfDifferentContextsAreIndependent().check(PRODUCTION_CODE);
    }

    @Test
    void applicationUsesOnlyTheJdkAndInnerLayers() {
        architecture.applicationUsesOnlyTheJdkAndInnerLayers().check(PRODUCTION_CODE);
    }

    @Test
    void contextsAreFreeOfCycles() {
        architecture.contextsAreFreeOfCycles().check(PRODUCTION_CODE);
    }
}
