package zone.ancap.mechamises.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.lang.ArchRule;

/**
 * The dependency rules every bounded context has to follow.
 *
 * <p>A bounded context is a direct sub-package of the root package. Inside it, code lives in one of three layers:
 * {@code domain} (the model and its rules), {@code application} (use cases) and {@code adapter} (everything that
 * talks to the outside world).
 *
 * <p>A rule that finds no code to check passes: a context does not need every layer from its first day.
 * {@link HexagonalArchitectureTest} proves that each rule still catches its violation.
 */
final class HexagonalArchitecture {

    private final String anyDomain;
    private final String anyApplication;
    private final String anyAdapter;
    private final String eachDomain;
    private final String eachContext;

    private HexagonalArchitecture(String rootPackage) {
        this.anyDomain = rootPackage + ".*.domain..";
        this.anyApplication = rootPackage + ".*.application..";
        this.anyAdapter = rootPackage + ".*.adapter..";
        this.eachDomain = rootPackage + ".(*).domain..";
        this.eachContext = rootPackage + ".(*)..";
    }

    static HexagonalArchitecture of(String rootPackage) {
        return new HexagonalArchitecture(rootPackage);
    }

    /** The domain is plain Java: no framework, no use cases, no adapters. */
    ArchRule domainDependsOnlyOnTheJdkAndItself() {
        return classes()
                .that()
                .resideInAPackage(anyDomain)
                .should()
                .onlyDependOnClassesThat()
                .resideInAnyPackage("java..", anyDomain)
                .allowEmptyShould(true);
    }

    /** Each context owns its model: one domain is never built on another context's domain. */
    ArchRule domainsOfDifferentContextsAreIndependent() {
        return slices().matching(eachDomain).should().notDependOnEachOther().allowEmptyShould(true);
    }

    /** Use cases reach the outside world through ports, never through an adapter directly. */
    ArchRule applicationDoesNotDependOnAdapters() {
        return noClasses()
                .that()
                .resideInAPackage(anyApplication)
                .should()
                .dependOnClassesThat()
                .resideInAPackage(anyAdapter)
                .allowEmptyShould(true);
    }

    /** Contexts may use each other, but never in a circle. */
    ArchRule contextsAreFreeOfCycles() {
        return slices().matching(eachContext).should().beFreeOfCycles().allowEmptyShould(true);
    }
}
