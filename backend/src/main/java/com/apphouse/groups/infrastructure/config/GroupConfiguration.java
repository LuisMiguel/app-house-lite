package com.apphouse.groups.infrastructure.config;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.groups.application.service.GroupHierarchyService;
import com.apphouse.groups.application.service.GroupManagementService;
import com.apphouse.groups.domain.port.in.GroupHierarchyUseCase;
import com.apphouse.groups.domain.port.in.GroupManagementUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.groups.infrastructure.persistence.GroupMapper;
import com.apphouse.groups.infrastructure.persistence.GroupPersistenceAdapter;
import com.apphouse.groups.infrastructure.persistence.GroupSpringDataRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring de beans del dominio de grupos (constructor injection, sin anotaciones en dominio).
 */
@Configuration
public class GroupConfiguration {

    @Bean
    public GroupMapper groupMapper() {
        return new GroupMapper();
    }

    @Bean
    public GroupRepository groupRepository(
            GroupSpringDataRepository repository, GroupMapper mapper) {
        return new GroupPersistenceAdapter(repository, mapper);
    }

    @Bean
    public GroupHierarchyUseCase groupHierarchyUseCase(GroupRepository groupRepository) {
        return new GroupHierarchyService(groupRepository);
    }

    @Bean
    public GroupManagementUseCase groupManagementUseCase(
            GroupRepository groupRepository,
            UserRepository userRepository,
            AuthorizationUseCase authorizationUseCase,
            AuditLogRecorder auditLogRecorder) {
        return new GroupManagementService(
                groupRepository,
                userRepository,
                authorizationUseCase,
                auditLogRecorder,
                Clock.systemUTC());
    }
}
