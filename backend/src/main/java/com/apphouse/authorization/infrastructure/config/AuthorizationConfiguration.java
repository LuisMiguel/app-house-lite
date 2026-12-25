package com.apphouse.authorization.infrastructure.config;

import com.apphouse.authorization.application.service.AuthorizationService;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring del motor de autorización (constructor injection, sin anotaciones en dominio/aplicación).
 */
@Configuration
public class AuthorizationConfiguration {

    @Bean
    public AuthorizationUseCase authorizationUseCase(
            UserRepository userRepository,
            ModuleRepository moduleRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            GroupRepository groupRepository) {
        return new AuthorizationService(
                userRepository, moduleRepository, userModuleRoleRepository, groupRepository);
    }
}
