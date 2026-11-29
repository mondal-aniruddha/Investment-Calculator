package com.infinance;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * ArchUnit layer boundary rules.
 *
 * <p>Rules enforced:
 * <ol>
 *   <li>Engine classes (pure domain) must not import any Spring Framework types.</li>
 *   <li>Controller classes must not access JPA repositories directly.</li>
 * </ol>
 */
class LayerArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.infinance");
    }

    /**
     * Pure domain engines must stay framework-free.
     * No class in any *.engine package may reference org.springframework.*.
     */
    @Test
    void enginesMustNotDependOnSpring() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..engine..")
                .should().dependOnClassesThat()
                .resideInAPackage("org.springframework..")
                .because("Domain engines must be pure Java with no framework dependencies");
        rule.check(classes);
    }

    /**
     * Controllers must not reach into repositories directly —
     * all data access must go through an application service.
     */
    @Test
    void controllersMustNotAccessRepositoriesDirectly() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..controller..")
                .should().dependOnClassesThat()
                .resideInAPackage("..repository..")
                .because("Controllers must delegate to application services, not access repositories directly");
        rule.check(classes);
    }
}
