package com.apphouse.modules.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.modules.application.service.ModuleCatalogService;
import com.apphouse.modules.domain.port.in.ModuleCatalogUseCase;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.modules.infrastructure.bootstrap.ModuleCatalogVerifier;
import com.apphouse.modules.infrastructure.persistence.ModuleMapper;
import com.apphouse.modules.infrastructure.persistence.ModulePersistenceAdapter;
import com.apphouse.modules.infrastructure.persistence.ModuleSpringDataRepository;
import org.junit.jupiter.api.Test;

class ModuleConfigurationTest {

    @Test
    void createsBeansForModulesDomain() {
        ModuleConfiguration configuration = new ModuleConfiguration();
        ModuleMapper mapper = configuration.moduleMapper();
        ModuleRepository repository =
                configuration.moduleRepository(mock(ModuleSpringDataRepository.class), mapper);
        ModuleCatalogUseCase catalogUseCase = configuration.moduleCatalogUseCase(
                mock(AuthorizationUseCase.class),
                repository,
                mock(AuditLogRecorder.class));
        ModuleCatalogVerifier verifier = configuration.moduleCatalogVerifier(repository);

        assertThat(mapper).isNotNull();
        assertThat(repository).isInstanceOf(ModulePersistenceAdapter.class);
        assertThat(catalogUseCase).isInstanceOf(ModuleCatalogService.class);
        assertThat(verifier).isNotNull();
    }
}
