package com.apphouse.modules.infrastructure.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Comprueba que un fallo del verificador detiene el arranque de Spring con el código ausente.
 */
class ModuleCatalogStartupFailureTest {

    @Test
    void startupFailsNamingMissingModulesDeclaredInCode() {
        ModuleRepository repository = fixedRepository(List.of(
                new Module(1L, "users", "Users", null, true),
                new Module(2L, "groups", "Groups", null, true),
                new Module(3L, "modules", "Modules", null, true),
                new Module(4L, "access-logs", "Access logs", null, true)));

        Throwable thrown = catchThrowable(() -> startApplication(repository));

        assertThat(thrown).isNotNull();
        assertThat(causeMessages(thrown))
                .anyMatch(message -> message.contains(
                        "Missing modules declared in code: "
                                + "[mailbox, mail-filters, invoices]"));
    }

    @Test
    void startupFailsNamingSystemAndBusinessModulesWhenAllMissing() {
        ModuleRepository repository = fixedRepository(List.of(
                new Module(1L, "users", "Users", null, true),
                new Module(2L, "groups", "Groups", null, true)));

        Throwable thrown = catchThrowable(() -> startApplication(repository));

        assertThat(thrown).isNotNull();
        assertThat(causeMessages(thrown))
                .anyMatch(message -> message.contains(
                        "Missing modules declared in code: "
                                + "[modules, access-logs, mailbox, mail-filters, invoices]"));
    }

    @Test
    void startupSucceedsWhenAllDeclaredModulesExist() {
        ModuleRepository repository = fixedRepository(List.of(
                new Module(1L, "users", "Users", null, true),
                new Module(2L, "groups", "Groups", null, true),
                new Module(3L, "modules", "Modules", null, true),
                new Module(4L, "access-logs", "Access logs", null, true),
                new Module(5L, "mailbox", "Mailbox", null, true),
                new Module(6L, "mail-filters", "Mail filters", null, true),
                new Module(7L, "invoices", "Invoices", null, true)));

        try (ConfigurableApplicationContext context = startApplication(repository)) {
            assertThat(context.isActive()).isTrue();
        }
    }

    private static ConfigurableApplicationContext startApplication(ModuleRepository repository) {
        SpringApplicationBuilder builder = new SpringApplicationBuilder(VerifierConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties("spring.main.banner-mode=off");
        builder.initializers(context -> context.getBeanFactory()
                .registerSingleton("moduleRepository", repository));
        return builder.run();
    }

    private static ModuleRepository fixedRepository(List<Module> modules) {
        return new ModuleRepository() {
            @Override
            public Optional<Module> findByCode(String code) {
                return modules.stream().filter(module -> module.code().equals(code)).findFirst();
            }

            @Override
            public List<Module> findAll() {
                return modules;
            }

            @Override
            public Module save(Module module) {
                return module;
            }
        };
    }

    private static List<String> causeMessages(Throwable throwable) {
        List<String> messages = new ArrayList<>();
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            messages.add(String.valueOf(current.getMessage()));
        }
        return messages;
    }

    @Configuration
    static class VerifierConfiguration {

        @Bean
        ModuleCatalogVerifier moduleCatalogVerifier(ModuleRepository moduleRepository) {
            return new ModuleCatalogVerifier(moduleRepository);
        }
    }
}
