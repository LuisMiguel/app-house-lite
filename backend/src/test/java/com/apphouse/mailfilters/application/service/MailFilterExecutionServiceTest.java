package com.apphouse.mailfilters.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterExecution;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionPage;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionView;
import com.apphouse.mailfilters.domain.model.MailFilterNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunPage;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.model.MailFilterSummary;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MailFilterExecutionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant STARTED = Instant.parse("2026-12-26T09:59:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String ACTOR_EMAIL = "admin@example.com";

    private final MailFilterRepository filterRepository = mock(MailFilterRepository.class);
    private final MailAccountRepository accountRepository = mock(MailAccountRepository.class);
    private final MailFilterExecutionRepository executionRepository =
            mock(MailFilterExecutionRepository.class);
    private final MailFilterRunRepository runRepository = mock(MailFilterRunRepository.class);
    private final MailFilterRunLauncher runLauncher = mock(MailFilterRunLauncher.class);
    private final AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);
    private final AuditLogRecorder auditLogRecorder = mock(AuditLogRecorder.class);
    private final MailFilterExecutionService service = new MailFilterExecutionService(
            filterRepository,
            accountRepository,
            executionRepository,
            runRepository,
            runLauncher,
            authorization,
            auditLogRecorder,
            CLOCK);

    private final User admin = new User(
            7L, ACTOR_EMAIL, "Admin", "User", UserStatus.APPROVED, 1L, NOW, NOW, null, 0);
    private AuthorizationContext context;
    private MailFilter filter;
    private MailAccount account;
    private MailFilterRun manualRun;

    @BeforeEach
    void setUp() {
        context = mock(AuthorizationContext.class);
        given(context.actor()).willReturn(admin);
        given(authorization.authorizeModule(ACTOR_EMAIL, "mail-filters"))
                .willReturn(context);
        filter = filter(1L, 10L, false);
        account = new MailAccount(
                10L, "Factura luz", "factura@example.com", null, 99L,
                MailAccountStatus.CONNECTED, null, null, null, null, NOW, 0);
        given(filterRepository.findActiveById(1L)).willReturn(Optional.of(filter));
        given(accountRepository.findById(10L)).willReturn(Optional.of(account));
        manualRun = new MailFilterRun(
                500L, 1L, STARTED, null, MailFilterRunTrigger.MANUAL, 7L, 0, 0, null);
    }

    @Test
    void startsManualRunOnInactiveFilterAndAuditsWithoutContent() {
        given(runLauncher.launchManual(1L, 7L))
                .willReturn(new MailFilterRunLauncher.LaunchResult<>(manualRun, null));

        MailFilterRun result = service.startManualRun(ACTOR_EMAIL, 1L);

        assertThat(result).isSameAs(manualRun);
        verify(authorization).requireElementInScope(context, 99L);
        verify(authorization).requireWrite(context);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.actorId()).isEqualTo(7L);
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_FILTER_RUN_MANUAL);
        assertThat(event.entityType()).isEqualTo(AuditEntityTypes.MAIL_FILTER);
        assertThat(event.entityId()).isEqualTo(1L);
        assertThat(event.groupId()).isEqualTo(99L);
        assertThat(event.previousValue()).isNull();
        assertThat(event.newValue())
                .containsEntry("runId", 500L)
                .containsEntry("trigger", "MANUAL")
                .containsEntry("startedAt", STARTED.toString())
                .doesNotContainKeys("subject", "sender", "content", "attachments");
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void rejectsUnauthenticatedAndInaccessibleModule() {
        org.mockito.BDDMockito.willThrow(new AuthenticationRequiredException("auth"))
                .given(authorization).authorizeModule(ACTOR_EMAIL, "mail-filters");
        assertThatThrownBy(() -> service.startManualRun(ACTOR_EMAIL, 1L))
                .isInstanceOf(AuthenticationRequiredException.class);

        org.mockito.BDDMockito.willThrow(new ModuleInaccessibleException("module"))
                .given(authorization).authorizeModule(ACTOR_EMAIL, "mail-filters");
        assertThatThrownBy(() -> service.startManualRun(ACTOR_EMAIL, 1L))
                .isInstanceOf(ModuleInaccessibleException.class);
        verify(runLauncher, never()).launchManual(any(), any());
    }

    @Test
    void rejectsOutOfScopeAndReaderWrite() {
        doThrow(new ScopeViolationException("scope"))
                .when(authorization).requireElementInScope(context, 99L);
        assertThatThrownBy(() -> service.startManualRun(ACTOR_EMAIL, 1L))
                .isInstanceOf(ScopeViolationException.class);

        org.mockito.Mockito.reset(authorization);
        given(authorization.authorizeModule(ACTOR_EMAIL, "mail-filters"))
                .willReturn(context);
        doThrow(new WriteOperationForbiddenException("readonly"))
                .when(authorization).requireWrite(context);
        assertThatThrownBy(() -> service.startManualRun(ACTOR_EMAIL, 1L))
                .isInstanceOf(WriteOperationForbiddenException.class);
        verify(runLauncher, never()).launchManual(any(), any());
    }

    @Test
    void rejectsMissingFilterAccountAndNullFilterId() {
        assertThatThrownBy(() -> service.startManualRun(ACTOR_EMAIL, 99L))
                .isInstanceOf(MailFilterNotFoundException.class);
        assertThatThrownBy(() -> service.startManualRun(ACTOR_EMAIL, null))
                .isInstanceOf(MailFilterNotFoundException.class);

        MailFilter missingAccountFilter = filter(2L, 999L, false);
        given(filterRepository.findActiveById(2L)).willReturn(Optional.of(missingAccountFilter));
        given(accountRepository.findById(999L)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.startManualRun(ACTOR_EMAIL, 2L))
                .isInstanceOf(MailAccountNotFoundException.class);
        verify(runLauncher, never()).launchManual(any(), any());
        verify(auditLogRecorder, never()).record(any());
    }

    @Test
    void reprocessResetsRetryablePairsAndAuditsScopeAndAffected() {
        given(executionRepository.resetForReprocess(1L, false, NOW)).willReturn(3);
        given(runLauncher.<Integer>launchManual(eq(1L), eq(7L), isNull(), any()))
                .willAnswer(invocation -> {
                    MailFilterRunLauncher.LockedAction<Integer> action =
                            invocation.getArgument(3);
                    return new MailFilterRunLauncher.LaunchResult<>(manualRun, action.execute(NOW));
                });

        MailFilterRun result = service.reprocess(ACTOR_EMAIL, 1L, false);

        assertThat(result).isSameAs(manualRun);
        verify(executionRepository).resetForReprocess(1L, false, NOW);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_FILTER_REPROCESSED);
        assertThat(event.newValue())
                .containsEntry("scope", "FAILED")
                .containsEntry("affected", 3)
                .containsEntry("runId", 500L);
    }

    @Test
    void reprocessAllUsesAllScope() {
        given(executionRepository.resetForReprocess(1L, true, NOW)).willReturn(0);
        given(runLauncher.<Integer>launchManual(eq(1L), eq(7L), isNull(), any()))
                .willAnswer(invocation -> {
                    MailFilterRunLauncher.LockedAction<Integer> action =
                            invocation.getArgument(3);
                    return new MailFilterRunLauncher.LaunchResult<>(manualRun, action.execute(NOW));
                });

        service.reprocess(ACTOR_EMAIL, 1L, true);

        AuditEvent event = capturedSingleAudit();
        assertThat(event.newValue())
                .containsEntry("scope", "ALL")
                .containsEntry("affected", 0)
                .containsEntry("runId", 500L);
    }

    @Test
    void reprocessMessageResetsSinglePairAndAudits() {
        MailFilterExecution existing = new MailFilterExecution(
                1L, 50L, MailFilterExecutionStatus.ERROR, 2, "boom",
                STARTED, STARTED.plusSeconds(30), null);
        given(executionRepository.find(1L, 50L)).willReturn(Optional.of(existing));
        given(executionRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));
        given(runLauncher.<Integer>launchManual(eq(1L), eq(7L), eq(50L), any()))
                .willAnswer(invocation -> {
                    MailFilterRunLauncher.LockedAction<Integer> action =
                            invocation.getArgument(3);
                    return new MailFilterRunLauncher.LaunchResult<>(manualRun, action.execute(NOW));
                });

        MailFilterRun result = service.reprocessMessage(ACTOR_EMAIL, 1L, 50L);

        assertThat(result).isSameAs(manualRun);
        ArgumentCaptor<MailFilterExecution> saved =
                ArgumentCaptor.forClass(MailFilterExecution.class);
        verify(executionRepository).save(saved.capture());
        assertThat(saved.getValue()).isEqualTo(existing.pendingForRetry(NOW));
        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_FILTER_REPROCESSED);
        assertThat(event.newValue())
                .containsEntry("scope", "SINGLE")
                .containsEntry("messageId", 50L)
                .containsEntry("affected", 1)
                .containsEntry("runId", 500L);
    }

    @Test
    void reprocessMessageNotFoundAndNullMessageIdFailWithNotFound() {
        given(runLauncher.<Integer>launchManual(eq(1L), eq(7L), eq(50L), any()))
                .willAnswer(invocation -> {
                    MailFilterRunLauncher.LockedAction<Integer> action =
                            invocation.getArgument(3);
                    return new MailFilterRunLauncher.LaunchResult<>(manualRun, action.execute(NOW));
                });
        given(executionRepository.find(1L, 50L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.reprocessMessage(ACTOR_EMAIL, 1L, 50L))
                .isInstanceOf(MailFilterExecutionNotFoundException.class);
        assertThatThrownBy(() -> service.reprocessMessage(ACTOR_EMAIL, 1L, null))
                .isInstanceOf(MailFilterExecutionNotFoundException.class);
        verify(executionRepository, never()).save(any());
        verify(auditLogRecorder, never()).record(any());
    }

    @Test
    void listsExecutionsAndRunsForReaderWithoutWriteRequirement() {
        MailFilterExecutionView view = new MailFilterExecutionView(
                50L, MailFilterExecutionStatus.PROCESSED, 1, null, STARTED, null, STARTED,
                "Asunto", "sender@example.com", STARTED);
        MailFilterExecutionPage page =
                new MailFilterExecutionPage(List.of(view), 1, 10, 1, 1);
        given(executionRepository.findPage(1L, MailFilterExecutionStatus.PROCESSED, 1, 10))
                .willReturn(page);
        MailFilterRunPage runPage = new MailFilterRunPage(List.of(manualRun), 0, 20, 1, 1);
        given(runRepository.findRuns(1L, 0, 20)).willReturn(runPage);

        MailFilterExecutionPage executions = service.listExecutions(
                ACTOR_EMAIL, 1L, MailFilterExecutionStatus.PROCESSED, 1, 10);
        MailFilterRunPage runs = service.listRuns(ACTOR_EMAIL, 1L, 0, 20);

        assertThat(executions).isSameAs(page);
        assertThat(runs).isSameAs(runPage);
        verify(authorization, never()).requireWrite(any());
    }

    @Test
    void summaryCountsAllStatesAndDefaultsMissingValues() {
        given(runRepository.findLatestStartedAt(1L)).willReturn(Optional.of(STARTED));
        given(runRepository.existsUnfinishedByFilterId(1L)).willReturn(true);
        given(executionRepository.countByStatus(1L)).willReturn(Map.of(
                MailFilterExecutionStatus.PENDING, 2L,
                MailFilterExecutionStatus.PROCESSED, 5L,
                MailFilterExecutionStatus.ERROR, 1L));

        MailFilterSummary summary = service.summary(ACTOR_EMAIL, 1L);

        assertThat(summary.lastRunAt()).isEqualTo(STARTED);
        assertThat(summary.running()).isTrue();
        assertThat(summary.pending()).isEqualTo(2);
        assertThat(summary.processed()).isEqualTo(5);
        assertThat(summary.error()).isEqualTo(1);
        assertThat(summary.failed()).isZero();
        verify(authorization, never()).requireWrite(any());

        given(runRepository.findLatestStartedAt(1L)).willReturn(Optional.empty());
        given(runRepository.existsUnfinishedByFilterId(1L)).willReturn(false);
        given(executionRepository.countByStatus(1L)).willReturn(null);
        MailFilterSummary empty = service.summary(ACTOR_EMAIL, 1L);
        assertThat(empty.lastRunAt()).isNull();
        assertThat(empty.running()).isFalse();
        assertThat(empty.pending()).isZero();
        assertThat(empty.processed()).isZero();
        assertThat(empty.error()).isZero();
        assertThat(empty.failed()).isZero();
    }

    @Test
    void auditFailureDoesNotRevertManualRun() {
        given(runLauncher.launchManual(1L, 7L))
                .willReturn(new MailFilterRunLauncher.LaunchResult<>(manualRun, null));
        doThrow(new IllegalStateException("audit down"))
                .when(auditLogRecorder).record(any(AuditEvent.class));

        assertThat(service.startManualRun(ACTOR_EMAIL, 1L)).isSameAs(manualRun);
        verify(runLauncher).launchManual(1L, 7L);
    }

    @Test
    void listOperationsEnforceModuleAuthorization() {
        given(authorization.authorizeModule(ACTOR_EMAIL, "mail-filters"))
                .willThrow(new ModuleInaccessibleException("module"));
        assertThatThrownBy(() -> service.listExecutions(ACTOR_EMAIL, 1L, null, 0, 20))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.listRuns(ACTOR_EMAIL, 1L, 0, 20))
                .isInstanceOf(ModuleInaccessibleException.class);
        assertThatThrownBy(() -> service.summary(ACTOR_EMAIL, 1L))
                .isInstanceOf(ModuleInaccessibleException.class);
    }

    private AuditEvent capturedSingleAudit() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditLogRecorder).record(captor.capture());
        return captor.getValue();
    }

    private static MailFilter filter(Long id, Long accountId, boolean active) {
        MailFilterCriteria criteria = new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "factura"), null, null, null, null);
        return new MailFilter(
                id, accountId, "Factura luz", null, criteria, "EXAMPLE_A", 5, active, false,
                NOW, 0);
    }
}
