package com.apphouse.audit.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.apphouse.audit.application.service.AccessLogService;
import com.apphouse.audit.application.service.LogRetentionService;
import com.apphouse.audit.domain.port.in.AccessLogQueryUseCase;
import com.apphouse.audit.domain.port.in.AuditLogQueryUseCase;
import com.apphouse.audit.domain.port.in.LogRetentionUseCase;
import com.apphouse.audit.infrastructure.events.AccessEventPublisherAdapter;
import com.apphouse.audit.infrastructure.events.AuditLogRecorderAdapter;
import com.apphouse.audit.infrastructure.persistence.AccessLogMapper;
import com.apphouse.audit.infrastructure.persistence.AccessLogSpringDataRepository;
import com.apphouse.audit.infrastructure.persistence.AuditLogMapper;
import com.apphouse.audit.infrastructure.persistence.AuditLogSpringDataRepository;
import com.apphouse.audit.infrastructure.persistence.LogRetentionPersistenceAdapter;
import com.apphouse.audit.infrastructure.scheduler.LogRetentionScheduler;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.users.domain.port.out.UserRepository;
import org.junit.jupiter.api.Test;

class AuditConfigurationTest {

    private final AuditConfiguration configuration = new AuditConfiguration();

    @Test
    void createsBeansForAuditDomain() {
        AccessLogMapper accessMapper = configuration.accessLogMapper();
        AuditLogMapper auditMapper = configuration.auditLogMapper();
        AccessLogSpringDataRepository accessSpring =
                mock(AccessLogSpringDataRepository.class);
        AuditLogSpringDataRepository auditSpring =
                mock(AuditLogSpringDataRepository.class);
        var accessRepository = configuration.accessLogRepository(accessSpring, accessMapper);
        var auditRepository = configuration.auditLogRepository(auditSpring, auditMapper);
        var retentionRepository =
                configuration.logRetentionRepository(accessSpring, auditSpring);
        AccessLogService accessLogService = configuration.accessLogService(
                accessRepository, mock(UserRepository.class));
        AccessEventPublisher publisher = configuration.accessEventPublisher(accessLogService);
        var recorder = configuration.auditLogRecorder(auditRepository);
        AccessLogQueryUseCase accessQuery = configuration.accessLogQueryUseCase(
                mock(AuthorizationUseCase.class), accessRepository);
        AuditLogQueryUseCase auditQuery = configuration.auditLogQueryUseCase(
                mock(AuthorizationUseCase.class), auditRepository);
        LogRetentionUseCase retentionUseCase = configuration.logRetentionUseCase(
                retentionRepository, 12);
        LogRetentionScheduler scheduler = configuration.logRetentionScheduler(retentionUseCase);

        assertThat(accessMapper).isNotNull();
        assertThat(auditMapper).isNotNull();
        assertThat(accessRepository).isNotNull();
        assertThat(auditRepository).isNotNull();
        assertThat(retentionRepository).isInstanceOf(LogRetentionPersistenceAdapter.class);
        assertThat(accessLogService).isNotNull();
        assertThat(publisher).isInstanceOf(AccessEventPublisherAdapter.class);
        assertThat(recorder).isInstanceOf(AuditLogRecorderAdapter.class);
        assertThat(accessQuery).isNotNull();
        assertThat(auditQuery).isNotNull();
        assertThat(retentionUseCase).isInstanceOf(LogRetentionService.class);
        assertThat(scheduler).isInstanceOf(LogRetentionScheduler.class);
    }

    @Test
    void rejectsNonPositiveRetentionMonthsAtStartup() {
        var repository = configuration.logRetentionRepository(
                mock(AccessLogSpringDataRepository.class),
                mock(AuditLogSpringDataRepository.class));

        assertThatThrownBy(() -> configuration.logRetentionUseCase(repository, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("retention-months");
    }
}
