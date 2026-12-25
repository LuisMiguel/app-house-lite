package com.apphouse.audit.infrastructure.config;

import com.apphouse.audit.application.service.AccessLogQueryService;
import com.apphouse.audit.application.service.AccessLogService;
import com.apphouse.audit.application.service.AuditLogQueryService;
import com.apphouse.audit.application.service.AuditLogService;
import com.apphouse.audit.application.service.LogRetentionService;
import com.apphouse.audit.domain.port.in.AccessLogQueryUseCase;
import com.apphouse.audit.domain.port.in.AuditLogQueryUseCase;
import com.apphouse.audit.domain.port.in.LogRetentionUseCase;
import com.apphouse.audit.domain.port.out.AccessLogRepository;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.audit.domain.port.out.AuditLogRepository;
import com.apphouse.audit.domain.port.out.LogRetentionRepository;
import com.apphouse.audit.infrastructure.events.AccessEventPublisherAdapter;
import com.apphouse.audit.infrastructure.events.AuditLogRecorderAdapter;
import com.apphouse.audit.infrastructure.persistence.AccessLogMapper;
import com.apphouse.audit.infrastructure.persistence.AccessLogPersistenceAdapter;
import com.apphouse.audit.infrastructure.persistence.AccessLogSpringDataRepository;
import com.apphouse.audit.infrastructure.persistence.AuditLogMapper;
import com.apphouse.audit.infrastructure.persistence.AuditLogPersistenceAdapter;
import com.apphouse.audit.infrastructure.persistence.AuditLogSpringDataRepository;
import com.apphouse.audit.infrastructure.persistence.LogRetentionPersistenceAdapter;
import com.apphouse.audit.infrastructure.scheduler.LogRetentionScheduler;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Wiring del módulo {@code audit} (constructor injection, dominio/aplicación Java puro) y
 * activación de la planificación de la retención.
 */
@Configuration
@EnableScheduling
public class AuditConfiguration {

    @Bean
    public AccessLogMapper accessLogMapper() {
        return new AccessLogMapper();
    }

    @Bean
    public AuditLogMapper auditLogMapper() {
        return new AuditLogMapper();
    }

    @Bean
    public AccessLogRepository accessLogRepository(
            AccessLogSpringDataRepository repository, AccessLogMapper mapper) {
        return new AccessLogPersistenceAdapter(repository, mapper);
    }

    @Bean
    public AuditLogRepository auditLogRepository(
            AuditLogSpringDataRepository repository, AuditLogMapper mapper) {
        return new AuditLogPersistenceAdapter(repository, mapper);
    }

    @Bean
    public LogRetentionRepository logRetentionRepository(
            AccessLogSpringDataRepository accessLogSpringDataRepository,
            AuditLogSpringDataRepository auditLogSpringDataRepository) {
        return new LogRetentionPersistenceAdapter(
                accessLogSpringDataRepository, auditLogSpringDataRepository);
    }

    @Bean
    public AccessLogService accessLogService(
            AccessLogRepository accessLogRepository, UserRepository userRepository) {
        return new AccessLogService(accessLogRepository, userRepository, Clock.systemUTC());
    }

    @Bean
    public AccessEventPublisher accessEventPublisher(AccessLogService accessLogService) {
        return new AccessEventPublisherAdapter(accessLogService);
    }

    @Bean
    public AuditLogRecorder auditLogRecorder(AuditLogRepository auditLogRepository) {
        return new AuditLogRecorderAdapter(
                new AuditLogService(auditLogRepository, Clock.systemUTC()));
    }

    @Bean
    public AccessLogQueryUseCase accessLogQueryUseCase(
            AuthorizationUseCase authorizationUseCase,
            AccessLogRepository accessLogRepository) {
        return new AccessLogQueryService(authorizationUseCase, accessLogRepository);
    }

    @Bean
    public AuditLogQueryUseCase auditLogQueryUseCase(
            AuthorizationUseCase authorizationUseCase,
            AuditLogRepository auditLogRepository) {
        return new AuditLogQueryService(authorizationUseCase, auditLogRepository);
    }

    @Bean
    public LogRetentionUseCase logRetentionUseCase(
            LogRetentionRepository logRetentionRepository,
            @Value("${app.logs.retention-months:12}") int retentionMonths) {
        return new LogRetentionService(
                logRetentionRepository, Clock.systemUTC(), retentionMonths);
    }

    @Bean
    public LogRetentionScheduler logRetentionScheduler(
            LogRetentionUseCase logRetentionUseCase) {
        return new LogRetentionScheduler(logRetentionUseCase);
    }
}
