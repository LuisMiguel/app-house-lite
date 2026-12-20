package com.apphouse.modules.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.modules.domain.port.out.ModuleRepository;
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

        assertThat(mapper).isNotNull();
        assertThat(repository).isInstanceOf(ModulePersistenceAdapter.class);
    }
}
