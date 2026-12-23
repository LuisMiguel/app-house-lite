package com.apphouse.modules.infrastructure.config;

import com.apphouse.modules.application.service.ModuleCatalogService;
import com.apphouse.modules.domain.port.in.ModuleCatalogUseCase;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import com.apphouse.modules.infrastructure.bootstrap.ModuleCatalogVerifier;
import com.apphouse.modules.infrastructure.persistence.ModuleMapper;
import com.apphouse.modules.infrastructure.persistence.ModulePersistenceAdapter;
import com.apphouse.modules.infrastructure.persistence.ModuleSpringDataRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring de beans del dominio de módulos (constructor injection).
 */
@Configuration
public class ModuleConfiguration {

    @Bean
    public ModuleMapper moduleMapper() {
        return new ModuleMapper();
    }

    @Bean
    public ModuleRepository moduleRepository(
            ModuleSpringDataRepository repository, ModuleMapper mapper) {
        return new ModulePersistenceAdapter(repository, mapper);
    }

    @Bean
    public ModuleCatalogUseCase moduleCatalogUseCase(
            UserRepository userRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            ModuleRepository moduleRepository) {
        return new ModuleCatalogService(
                userRepository, userModuleRoleRepository, moduleRepository);
    }

    @Bean
    public ModuleCatalogVerifier moduleCatalogVerifier(ModuleRepository moduleRepository) {
        return new ModuleCatalogVerifier(moduleRepository);
    }
}
