package zone.ancap.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.lang.ArchRule;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

record HexagonalArchitecture(String root) {
    private static final String BOOTSTRAP = "MechaMisesApplication";
    private static final List<String> LAYERS = List.of("domain", "application", "infrastructure");

    void checkLayout(JavaClasses code) {
        String entry = root + "." + BOOTSTRAP;
        assertThat(code.contain(entry)).as(entry).isTrue();
        for (String layer : LAYERS) {
            String prefix = root + "." + layer + ".";
            assertThat(code)
                    .as("Non-empty " + layer)
                    .anyMatch(type -> type.getPackageName().startsWith(prefix)
                            && !type.getSimpleName().equals("package-info"));
        }
        classes()
                .that()
                .doNotHaveFullyQualifiedName(entry)
                .should()
                .resideInAnyPackage(root + ".domain.*..", root + ".application.*..", root + ".infrastructure.*..")
                .check(code);
    }

    /** Empty directories and package-info.java can escape bytecode checks. */
    void checkSourceRoot(Path path) throws IOException {
        try (var entries = Files.list(path)) {
            assertThat(entries.map(file -> file.getFileName().toString()))
                    .containsExactlyInAnyOrder("domain", "application", "infrastructure", BOOTSTRAP + ".java");
        }
        for (String layer : LAYERS) {
            assertThat(path.resolve(layer)).isDirectory();
        }
        assertThat(path.resolve(BOOTSTRAP + ".java")).isRegularFile();
    }

    ArchRule domainDependsOnlyOnTheJdkAndItself() {
        return classes()
                .that()
                .resideInAPackage(root + ".domain..")
                .should()
                .onlyDependOnClassesThat()
                .resideInAnyPackage("java..", root + ".domain..");
    }

    ArchRule domainsOfDifferentContextsAreIndependent() {
        return slices().matching(root + ".domain.(*)..").should().notDependOnEachOther();
    }

    ArchRule applicationUsesOnlyTheJdkAndInnerLayers() {
        return classes()
                .that()
                .resideInAPackage(root + ".application..")
                .should()
                .onlyDependOnClassesThat()
                .resideInAnyPackage("java..", root + ".application..", root + ".domain..");
    }

    ArchRule contextsAreFreeOfCycles() {
        return slices().matching(root + ".*.(*)..").should().beFreeOfCycles();
    }
}
