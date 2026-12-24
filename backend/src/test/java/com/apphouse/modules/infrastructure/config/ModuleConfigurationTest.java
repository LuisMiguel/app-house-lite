package com.apphouse.modules.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.modules.application.service.ModuleCatalogService;
import com.apphouse.modules.domain.port.in.ModuleCatalogUseCase;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.modules.infrastructure.bootstrap.ModuleCatalogVerifier;
import com.apphouse.modules.infrastructure.persistence.ModuleMapper;
import com.apphouse.modules.infrastructure.persistence.ModulePersistenceAdapter;
import com.apphouse.modules.infrastructure.persistence.ModuleSpringDataRepository;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import org.junit.jupiter.api.Test;

class ModuleConfigurationTest {

    @Test
    void createsBeansForModulesDomain() {
        ModuleConfiguration configuration = new ModuleConfiguration();
        ModuleMapper mapper = configuration.moduleMapper();
        ModuleRepository repository =
                configuration.moduleRepository(mock(ModuleSpringDataRepository.class), mapper);
        ModuleCatalogUseCase catalogUseCase = configuration.moduleCatalogUseCase(
                mock(UserRepository.class),
                mock(UserModuleRoleRepository.class),
                repository);
        ModuleCatalogVerifier verifier = configuration.moduleCatalogVerifier(repository);

        assertThat(mapper).isNotNull();
        assertThat(repository).isInstanceOf(ModulePersistenceAdapter.class);
        assertThat(catalogUseCase).isInstanceOf(ModuleCatalogService.class);
        assertThat(verifier).isNotNull();
    }
}
