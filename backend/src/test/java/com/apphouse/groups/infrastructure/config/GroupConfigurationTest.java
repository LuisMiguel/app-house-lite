package com.apphouse.groups.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.groups.application.service.GroupHierarchyService;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.groups.infrastructure.persistence.GroupMapper;
import com.apphouse.groups.infrastructure.persistence.GroupPersistenceAdapter;
import com.apphouse.groups.infrastructure.persistence.GroupSpringDataRepository;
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
    }
}
