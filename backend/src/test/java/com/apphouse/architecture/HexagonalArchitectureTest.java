package com.apphouse.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

/**
 * Verificación automática de los límites hexagonales definidos en ADR-001.
 *
 * <p>Se usa la API programática de ArchUnit dentro de pruebas JUnit 5 para garantizar que las
 * reglas se ejecutan y se reportan como pruebas (el motor JUnit de ArchUnit no se descubría en
 * esta configuración de Surefire).</p>
 */
class HexagonalArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.apphouse");

    private static final ArchRule PING_DOMAIN_DEPENDS_ONLY_ON_JDK =
            classes()
                    .that().resideInAPackage("..ping.domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..ping.domain..");

    private static final ArchRule GROUPS_DOMAIN_DEPENDS_ONLY_ON_OWN_DOMAIN =
            classes()
                    .that().resideInAPackage("..groups.domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..groups.domain..");

    private static final ArchRule MODULES_DOMAIN_DEPENDS_ONLY_ON_OWN_DOMAIN =
            classes()
                    .that().resideInAPackage("..modules.domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..modules.domain..");

    private static final ArchRule USERS_DOMAIN_DEPENDS_ONLY_ON_OWN_DOMAIN =
            classes()
                    .that().resideInAPackage("..users.domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..users.domain..");

    private static final ArchRule AUTH_DOMAIN_DEPENDS_ONLY_ON_JDK_AND_USER_DOMAIN =
            classes()
                    .that().resideInAPackage("..auth.domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..auth.domain..", "..users.domain..");

    private static final ArchRule AUTHORIZATION_DOMAIN_DEPENDS_ONLY_ON_JDK_AND_USER_DOMAIN =
            classes()
                    .that().resideInAPackage("..authorization.domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..", "..authorization.domain..", "..users.domain..");

    private static final ArchRule MAILBOX_DOMAIN_DEPENDS_ONLY_ON_OWN_DOMAIN =
            classes()
                    .that().resideInAPackage("..mailbox.domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..mailbox.domain..");

    private static final ArchRule MAILFILTERS_DOMAIN_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..mailfilters.domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..mailfilters.domain..",
                            "..mailbox.domain..",
                            "org.slf4j..");

    private static final ArchRule MAILFILTERS_APPLICATION_DEPENDS_ONLY_ON_ALLOWED_DOMAINS =
            classes()
                    .that().resideInAPackage("..mailfilters.application..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..mailfilters.domain..",
                            "..mailfilters.application..",
                            "..mailbox.domain..",
                            "..authorization.domain..",
                            "..audit.domain..",
                            "..modules.domain..",
                            "..users.domain..",
                            "org.slf4j..")
                    .allowEmptyShould(true);

    private static final ArchRule MAILFILTERS_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..mailfilters.infrastructure..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..mailfilters.domain..",
                            "..mailfilters.application..",
                            "..mailfilters.infrastructure..",
                            "..mailbox.domain..",
                            "..mailbox.infrastructure.persistence..",
                            "..groups.domain..",
                            "..authorization.domain..",
                            "..authorization.infrastructure.persistence..",
                            "..audit.domain..",
                            "org.springframework..",
                            "jakarta..",
                            "org.hibernate..",
                            "org.slf4j..",
                            "net.javacrumbs.shedlock..");

    private static final ArchRule MAILFILTERS_API_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..mailfilters.api..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..mailfilters.domain..",
                            "..mailfilters.application..",
                            "..mailfilters.api..",
                            "..mailbox.domain..",
                            "..authorization.domain..",
                            "..shared.api.error..",
                            "io.swagger..",
                            "jakarta..",
                            "org.springframework..")
                    .allowEmptyShould(true);

    private static final ArchRule INVOICES_DOMAIN_DEPENDS_ONLY_ON_OWN_DOMAIN =
            classes()
                    .that().resideInAPackage("..invoices.domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..invoices.domain..");

    private static final ArchRule INVOICES_APPLICATION_DEPENDS_ONLY_ON_ALLOWED_DOMAINS =
            classes()
                    .that().resideInAPackage("..invoices.application..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..invoices.domain..",
                            "..invoices.application..",
                            "..mailfilters.domain..",
                            "..mailbox.domain..",
                            "..authorization.domain..",
                            "..audit.domain..",
                            "..modules.domain..",
                            "org.slf4j..")
                    .allowEmptyShould(true);

    private static final ArchRule INVOICES_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..invoices.infrastructure..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..invoices.domain..",
                            "..invoices.application..",
                            "..invoices.infrastructure..",
                            "..mailbox.domain..",
                            "..mailfilters.domain..",
                            "..authorization.domain..",
                            "..authorization.infrastructure.persistence..",
                            "..shared..",
                            "org.apache.pdfbox..",
                            "org.bouncycastle..",
                            "org.springframework..",
                            "jakarta..",
                            "org.slf4j..");

    private static final ArchRule INVOICES_API_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..invoices.api..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..invoices.domain..",
                            "..invoices.api..",
                            "..authorization.domain..",
                            "..shared.api.error..",
                            "io.swagger..",
                            "jakarta..",
                            "org.springframework..")
                    .allowEmptyShould(true);

    private static final ArchRule MAILFILTERS_DOES_NOT_DEPEND_ON_INVOICES =
            noClasses()
                    .that().resideInAnyPackage(
                            "..mailfilters.domain..",
                            "..mailfilters.application..",
                            "..mailfilters.api..",
                            "..mailfilters.infrastructure..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("..invoices..");

    private static final ArchRule MAILBOX_APPLICATION_DEPENDS_ONLY_ON_ALLOWED_DOMAINS =
            classes()
                    .that().resideInAPackage("..mailbox.application..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..mailbox.domain..",
                            "..mailbox.application..",
                            "..authorization.domain..",
                            "..audit.domain..",
                            "..modules.domain..",
                            "..users.domain..",
                            "org.slf4j..");

    private static final ArchRule AUDIT_DOMAIN_DEPENDS_ONLY_ON_JDK =
            classes()
                    .that().resideInAPackage("..audit.domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..audit.domain..");

    private static final ArchRule DOMAIN_DOES_NOT_DEPEND_ON_SPRING_OR_JPA =
            noClasses()
                    .that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("org.springframework..", "jakarta.persistence..");

    private static final ArchRule PING_APPLICATION_DEPENDS_ONLY_ON_DOMAIN =
            classes()
                    .that().resideInAPackage("..ping.application..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..ping.domain..", "..ping.application..");

    private static final ArchRule GROUPS_APPLICATION_DEPENDS_ONLY_ON_DOMAIN =
            classes()
                    .that().resideInAPackage("..groups.application..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..groups.domain..",
                            "..groups.application..",
                            "..authorization.domain..",
                            "..users.domain..",
                            "..modules.domain..",
                            "..audit.domain..");

    private static final ArchRule AUDIT_APPLICATION_DEPENDS_ONLY_ON_ALLOWED_DOMAINS =
            classes()
                    .that().resideInAPackage("..audit.application..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..audit.domain..",
                            "..audit.application..",
                            "..authorization.domain..",
                            "..users.domain..",
                            "..modules.domain..");

    private static final ArchRule USERS_APPLICATION_DEPENDS_ONLY_ON_DOMAIN =
            classes()
                    .that().resideInAPackage("..users.application..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..domain..", "..users.application..");

    private static final ArchRule MODULES_APPLICATION_DEPENDS_ONLY_ON_DOMAIN =
            classes()
                    .that().resideInAPackage("..modules.application..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..domain..", "..modules.application..");

    private static final ArchRule AUTH_APPLICATION_DEPENDS_ONLY_ON_DOMAIN =
            classes()
                    .that().resideInAPackage("..auth.application..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("java..", "..domain..", "..auth.application..");

    private static final ArchRule AUTHORIZATION_APPLICATION_DEPENDS_ONLY_ON_ALLOWED_DOMAINS =
            classes()
                    .that().resideInAPackage("..authorization.application..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..authorization.domain..",
                            "..authorization.application..",
                            "..users.domain..",
                            "..groups.domain..",
                            "..modules.domain..");

    private static final ArchRule PING_API_DOES_NOT_DEPEND_ON_INFRASTRUCTURE =
            noClasses()
                    .that().resideInAPackage("..ping.api..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("..ping.infrastructure..");

    private static final ArchRule API_DOES_NOT_DEPEND_ON_INFRASTRUCTURE =
            noClasses()
                    .that().resideInAPackage("..api..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("..infrastructure..");

    private static final ArchRule PING_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..ping.infrastructure..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..ping.domain..",
                            "..ping.application..",
                            "..ping.infrastructure..",
                            "org.springframework..");

    private static final ArchRule BUSINESS_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAnyPackage(
                            "..groups.infrastructure..",
                            "..modules.infrastructure..",
                            "..users.infrastructure..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..domain..",
                            "..application..",
                            "..infrastructure..",
                            "org.springframework..",
                            "jakarta..",
                            "org.slf4j..");

    private static final ArchRule MAILBOX_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..mailbox.infrastructure..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "javax..",
                            "..domain..",
                            "..application..",
                            "..infrastructure..",
                            "..authorization.infrastructure.persistence..",
                            "..auth.infrastructure.config..",
                            "org.springframework..",
                            "jakarta..",
                            "org.slf4j..",
                            "com.fasterxml.jackson.annotation..",
                            "net.javacrumbs..",
                            "org.hibernate..");

    private static final ArchRule AUTH_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..auth.infrastructure..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..auth.domain..",
                            "..auth.application..",
                            "..auth.infrastructure..",
                            "..authorization.domain..",
                            "..users.domain..",
                            "..groups.domain..",
                            "..audit.domain..",
                            "org.springframework..",
                            "jakarta..",
                            "org.slf4j..");

    private static final ArchRule AUDIT_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..audit.infrastructure..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..audit.domain..",
                            "..audit.application..",
                            "..audit.infrastructure..",
                            "..auth.domain..",
                            "..users.domain..",
                            "..modules.domain..",
                            "..authorization.domain..",
                            "..authorization.infrastructure.persistence..",
                            "org.springframework..",
                            "jakarta..",
                            "org.hibernate..",
                            "org.slf4j..",
                            "net.javacrumbs..");

    private static final ArchRule AUTHORIZATION_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..authorization.infrastructure..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..authorization.domain..",
                            "..authorization.application..",
                            "..authorization.infrastructure..",
                            "..users.domain..",
                            "..groups.domain..",
                            "..modules.domain..",
                            "org.springframework..",
                            "jakarta..",
                            "org.slf4j..");

    private static final ArchRule AUTH_API_DOES_NOT_DEPEND_ON_INFRASTRUCTURE =
            noClasses()
                    .that().resideInAPackage("..auth.api..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("..auth.infrastructure..");

    private static final ArchRule BUSINESS_API_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAnyPackage(
                            "..groups.api..", "..modules.api..", "..users.api..",
                            "..mailbox.api..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..domain..",
                            "..application..",
                            "..api..",
                            "io.swagger..",
                            "jakarta..",
                            "org.springframework..");

    private static final ArchRule AUDIT_API_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..audit.api..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "..audit.domain..",
                            "..audit.application..",
                            "..audit.api..",
                            "..authorization.domain..",
                            "..shared.api.error..",
                            "io.swagger..",
                            "jakarta..",
                            "org.springframework..");

    private static final ArchRule SHARED_ERROR_IS_TRANSVERSAL =
            noClasses()
                    .that().resideInAPackage("..shared.api.error..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("..ping..", "..groups..", "..modules..", "..users..",
                            "..auth..", "..audit..");

    private static final ArchRule SHARED_SCHEDULING_DEPENDS_ONLY_ON_ALLOWED_PACKAGES =
            classes()
                    .that().resideInAPackage("..shared.scheduling..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "java..",
                            "javax..",
                            "..shared.scheduling..",
                            "org.springframework..",
                            "net.javacrumbs..");

    @Test
    void domainDependsOnlyOnJdk() {
        PING_DOMAIN_DEPENDS_ONLY_ON_JDK.check(CLASSES);
        GROUPS_DOMAIN_DEPENDS_ONLY_ON_OWN_DOMAIN.check(CLASSES);
        MODULES_DOMAIN_DEPENDS_ONLY_ON_OWN_DOMAIN.check(CLASSES);
        USERS_DOMAIN_DEPENDS_ONLY_ON_OWN_DOMAIN.check(CLASSES);
        AUTH_DOMAIN_DEPENDS_ONLY_ON_JDK_AND_USER_DOMAIN.check(CLASSES);
        AUTHORIZATION_DOMAIN_DEPENDS_ONLY_ON_JDK_AND_USER_DOMAIN.check(CLASSES);
        AUDIT_DOMAIN_DEPENDS_ONLY_ON_JDK.check(CLASSES);
        MAILBOX_DOMAIN_DEPENDS_ONLY_ON_OWN_DOMAIN.check(CLASSES);
        MAILFILTERS_DOMAIN_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        INVOICES_DOMAIN_DEPENDS_ONLY_ON_OWN_DOMAIN.check(CLASSES);
    }

    @Test
    void domainDoesNotDependOnSpringOrJpa() {
        DOMAIN_DOES_NOT_DEPEND_ON_SPRING_OR_JPA.check(CLASSES);
    }

    @Test
    void applicationDependsOnlyOnDomain() {
        PING_APPLICATION_DEPENDS_ONLY_ON_DOMAIN.check(CLASSES);
        GROUPS_APPLICATION_DEPENDS_ONLY_ON_DOMAIN.check(CLASSES);
        USERS_APPLICATION_DEPENDS_ONLY_ON_DOMAIN.check(CLASSES);
        MODULES_APPLICATION_DEPENDS_ONLY_ON_DOMAIN.check(CLASSES);
        AUTH_APPLICATION_DEPENDS_ONLY_ON_DOMAIN.check(CLASSES);
        AUTHORIZATION_APPLICATION_DEPENDS_ONLY_ON_ALLOWED_DOMAINS.check(CLASSES);
        AUDIT_APPLICATION_DEPENDS_ONLY_ON_ALLOWED_DOMAINS.check(CLASSES);
        MAILBOX_APPLICATION_DEPENDS_ONLY_ON_ALLOWED_DOMAINS.check(CLASSES);
        MAILFILTERS_APPLICATION_DEPENDS_ONLY_ON_ALLOWED_DOMAINS.check(CLASSES);
        INVOICES_APPLICATION_DEPENDS_ONLY_ON_ALLOWED_DOMAINS.check(CLASSES);
    }

    @Test
    void apiDoesNotDependOnInfrastructure() {
        PING_API_DOES_NOT_DEPEND_ON_INFRASTRUCTURE.check(CLASSES);
        API_DOES_NOT_DEPEND_ON_INFRASTRUCTURE.check(CLASSES);
        AUTH_API_DOES_NOT_DEPEND_ON_INFRASTRUCTURE.check(CLASSES);
        AUDIT_API_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        MAILFILTERS_API_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        INVOICES_API_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        MAILFILTERS_DOES_NOT_DEPEND_ON_INVOICES.check(CLASSES);
    }

    @Test
    void infrastructureDependsOnlyOnAllowedPackages() {
        PING_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        BUSINESS_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        AUTH_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        AUTHORIZATION_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        AUDIT_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        SHARED_SCHEDULING_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        BUSINESS_API_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        MAILBOX_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        MAILFILTERS_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
        INVOICES_INFRASTRUCTURE_DEPENDS_ONLY_ON_ALLOWED_PACKAGES.check(CLASSES);
    }

    @Test
    void sharedErrorIsTransversal() {
        SHARED_ERROR_IS_TRANSVERSAL.check(CLASSES);
    }
}
