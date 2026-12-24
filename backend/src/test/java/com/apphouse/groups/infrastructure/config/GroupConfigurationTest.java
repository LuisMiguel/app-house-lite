package com.apphouse.groups.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.groups.application.service.GroupHierarchyService;
import com.apphouse.groups.application.service.GroupManagementService;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.groups.infrastructure.persistence.GroupMapper;
import com.apphouse.groups.infrastructure.persistence.GroupPersistenceAdapter;
import com.apphouse.groups.infrastructure.persistence.GroupSpringDataRepository;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import org.junit.jupiter.api.Test;

class GroupConfigurationTest {

    @Test
    void createsBeansForGroupsDomain() {
        GroupConfiguration configuration = new GroupConfiguration();
        GroupMapper mapper = configuration.groupMapper();
        GroupRepository repository = configuration.groupRepository(
                mock(GroupSpringDataRepository.class), mapper);

        assertThat(mapper).isNotNull();
        assertThat(repository).isInstanceOf(GroupPersistenceAdapter.class);
        assertThat(configuration.groupHierarchyUseCase(repository))
                .isInstanceOf(GroupHierarchyService.class);
        assertThat(configuration.groupManagementUseCase(
                        repository,
                        mock(UserRepository.class),
                        mock(UserModuleRoleRepository.class),
                        mock(ModuleRepository.class)))
                .isInstanceOf(GroupManagementService.class);
    }
}
