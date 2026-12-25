package com.apphouse.modules.infrastructure.config;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.modules.application.service.ModuleCatalogService;
import com.apphouse.modules.domain.port.in.ModuleCatalogUseCase;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.modules.infrastructure.bootstrap.ModuleCatalogVerifier;
import com.apphouse.modules.infrastructure.persistence.ModuleMapper;
import com.apphouse.modules.infrastructure.persistence.ModulePersistenceAdapter;
import com.apphouse.modules.infrastructure.persistence.ModuleSpringDataRepository;
import java.time.Clock;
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
            AuthorizationUseCase authorizationUseCase,
            ModuleRepository moduleRepository,
            AuditLogRecorder auditLogRecorder) {
        return new ModuleCatalogService(
                authorizationUseCase, moduleRepository, auditLogRecorder, Clock.systemUTC());
    }

    @Bean
    public ModuleCatalogVerifier moduleCatalogVerifier(ModuleRepository moduleRepository) {
        return new ModuleCatalogVerifier(moduleRepository);
    }
}
