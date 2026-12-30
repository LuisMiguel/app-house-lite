package com.apphouse.modules.infrastructure.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;

class ModuleCatalogVerifierTest {

    private final ModuleRepository moduleRepository = mock(ModuleRepository.class);
    private final ModuleCatalogVerifier verifier = new ModuleCatalogVerifier(moduleRepository);

    @Test
    void succeedsWhenAllDeclaredModulesExist() {
        given(moduleRepository.findAll()).willReturn(List.of(
                new Module(1L, "users", "Users", null, true),
                new Module(2L, "groups", "Groups", null, true),
                new Module(3L, "modules", "Modules", null, true),
                new Module(4L, "access-logs", "Access logs", null, true),
                new Module(5L, "mailbox", "Mailbox", null, true),
                new Module(6L, "mail-filters", "Mail filters", null, true),
                new Module(7L, "invoices", "Invoices", null, true)));

        assertThatCode(() -> verifier.run(null)).doesNotThrowAnyException();
        assertThat(verifier.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    }

    @Test
    void failsListingMissingBusinessModules() {
        given(moduleRepository.findAll()).willReturn(List.of(
                new Module(1L, "users", "Users", null, true),
                new Module(2L, "groups", "Groups", null, true),
                new Module(3L, "modules", "Modules", null, true),
                new Module(4L, "access-logs", "Access logs", null, true)));

        assertThatThrownBy(() -> verifier.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Missing modules declared in code: "
                        + "[mailbox, mail-filters, invoices]");
    }

    @Test
    void failsListingMissingSystemAndBusinessModules() {
        given(moduleRepository.findAll()).willReturn(List.of(
                new Module(1L, "users", "Users", null, true),
                new Module(2L, "groups", "Groups", null, true)));

        assertThatThrownBy(() -> verifier.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Missing modules declared in code: "
                        + "[modules, access-logs, mailbox, mail-filters, invoices]");
    }
}
