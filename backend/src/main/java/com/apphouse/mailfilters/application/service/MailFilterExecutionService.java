package com.apphouse.mailfilters.application.service;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterExecution;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionPage;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunPage;
import com.apphouse.mailfilters.domain.model.MailFilterSummary;
import com.apphouse.mailfilters.domain.port.in.MailFilterExecutionUseCase;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.modules.domain.model.DeclaredModule;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Caso de uso de ejecución manual, reproceso y consultas de ejecuciones de filtros. Java puro:
 * aplica la precedencia de autorización de HIST-015 (sesión → módulo → alcance → rol de escritura),
 * delega el lanzamiento en {@link MailFilterRunLauncher} y audita solo las acciones manuales o de
 * reproceso con el actor. No incluye contenido de correos en auditoría ni en logs.
 */
public class MailFilterExecutionService implements MailFilterExecutionUseCase {

    private final MailFilterRepository mailFilterRepository;
    private final MailAccountRepository mailAccountRepository;
    private final MailFilterExecutionRepository executionRepository;
    private final MailFilterRunRepository runRepository;
    private final MailFilterRunLauncher runLauncher;
    private final AuthorizationUseCase authorization;
    private final AuditLogRecorder auditLogRecorder;
    private final Clock clock;

    public MailFilterExecutionService(
            MailFilterRepository mailFilterRepository,
            MailAccountRepository mailAccountRepository,
            MailFilterExecutionRepository executionRepository,
            MailFilterRunRepository runRepository,
            MailFilterRunLauncher runLauncher,
            AuthorizationUseCase authorization,
            AuditLogRecorder auditLogRecorder,
            Clock clock) {
        this.mailFilterRepository = mailFilterRepository;
        this.mailAccountRepository = mailAccountRepository;
        this.executionRepository = executionRepository;
        this.runRepository = runRepository;
        this.runLauncher = runLauncher;
        this.authorization = authorization;
        this.auditLogRecorder = auditLogRecorder;
        this.clock = clock;
    }

    @Override
    public MailFilterRun startManualRun(String actorEmail, Long filterId) {
        AuthorizedFilter authorized = authorizeFilter(actorEmail, filterId, true);
        Long actorId = authorized.context().actor().id();
        MailFilterRun run = runLauncher.launchManual(filterId, actorId).run();
        recordAudit(
                actorId,
                AuditActions.MAIL_FILTER_RUN_MANUAL,
                filterId,
                authorized.account().groupId(),
                null,
                values(
                        "runId", run.id(),
                        "trigger", "MANUAL",
                        "startedAt", run.startedAt().toString()),
                clock.instant());
        return run;
    }

    @Override
    public MailFilterRun reprocess(String actorEmail, Long filterId, boolean all) {
        AuthorizedFilter authorized = authorizeFilter(actorEmail, filterId, true);
        Long actorId = authorized.context().actor().id();
        MailFilterRunLauncher.LaunchResult<Integer> launched = runLauncher.launchManual(
                filterId,
                actorId,
                null,
                now -> executionRepository.resetForReprocess(filterId, all, now));
        MailFilterRun run = launched.run();
        int affected = launched.actionResult() == null ? 0 : launched.actionResult();
        recordAudit(
                actorId,
                AuditActions.MAIL_FILTER_REPROCESSED,
                filterId,
                authorized.account().groupId(),
                null,
                values(
                        "scope", all ? "ALL" : "FAILED",
                        "affected", affected,
                        "runId", run.id()),
                clock.instant());
        return run;
    }

    @Override
    public MailFilterRun reprocessMessage(String actorEmail, Long filterId, Long messageId) {
        AuthorizedFilter authorized = authorizeFilter(actorEmail, filterId, true);
        if (messageId == null) {
            throw new MailFilterExecutionNotFoundException(
                    "Mail filter execution messageId is required");
        }
        Long actorId = authorized.context().actor().id();
        MailFilterRunLauncher.LaunchResult<Integer> launched = runLauncher.launchManual(
                filterId,
                actorId,
                messageId,
                now -> {
                    MailFilterExecution execution = executionRepository.find(filterId, messageId)
                            .orElseThrow(() -> new MailFilterExecutionNotFoundException(
                                    "Mail filter execution not found: " + messageId));
                    executionRepository.save(execution.pendingForRetry(now));
                    return 1;
                });
        MailFilterRun run = launched.run();
        recordAudit(
                actorId,
                AuditActions.MAIL_FILTER_REPROCESSED,
                filterId,
                authorized.account().groupId(),
                null,
                values(
                        "scope", "SINGLE",
                        "messageId", messageId,
                        "affected", 1,
                        "runId", run.id()),
                clock.instant());
        return run;
    }

    @Override
    public MailFilterExecutionPage listExecutions(
            String actorEmail,
            Long filterId,
            MailFilterExecutionStatus status,
            int page,
            int size) {
        MailFilter filter = authorizeFilter(actorEmail, filterId, false).filter();
        return executionRepository.findPage(filter.id(), status, page, size);
    }

    @Override
    public MailFilterRunPage listRuns(
            String actorEmail, Long filterId, int page, int size) {
        MailFilter filter = authorizeFilter(actorEmail, filterId, false).filter();
        return runRepository.findRuns(filter.id(), page, size);
    }

    @Override
    public MailFilterSummary summary(String actorEmail, Long filterId) {
        MailFilter filter = authorizeFilter(actorEmail, filterId, false).filter();
        Map<MailFilterExecutionStatus, Long> counts = executionRepository.countByStatus(filter.id());
        if (counts == null) {
            counts = Map.of();
        }
        Instant lastRunAt = runRepository.findLatestStartedAt(filter.id()).orElse(null);
        boolean running = runRepository.existsUnfinishedByFilterId(filter.id());
        return new MailFilterSummary(
                lastRunAt,
                running,
                counts.getOrDefault(MailFilterExecutionStatus.PENDING, 0L),
                counts.getOrDefault(MailFilterExecutionStatus.PROCESSED, 0L),
                counts.getOrDefault(MailFilterExecutionStatus.ERROR, 0L),
                counts.getOrDefault(MailFilterExecutionStatus.FAILED, 0L));
    }

    private AuthorizedFilter authorizeFilter(String actorEmail, Long filterId, boolean write) {
        AuthorizationContext context = authorization.authorizeModule(
                actorEmail, DeclaredModule.MAIL_FILTERS.code());
        MailFilter filter = requireFilter(filterId);
        MailAccount account = requireAccount(filter.accountId());
        authorization.requireElementInScope(context, account.groupId());
        if (write) {
            authorization.requireWrite(context);
        }
        return new AuthorizedFilter(context, filter, account);
    }

    private MailFilter requireFilter(Long filterId) {
        if (filterId == null) {
            throw new MailFilterNotFoundException("Mail filter id is required");
        }
        return mailFilterRepository.findActiveById(filterId)
                .orElseThrow(() -> new MailFilterNotFoundException(
                        "Mail filter not found: " + filterId));
    }

    private MailAccount requireAccount(Long accountId) {
        if (accountId == null) {
            throw new MailAccountNotFoundException("Mail account id is required");
        }
        return mailAccountRepository.findById(accountId)
                .orElseThrow(() -> new MailAccountNotFoundException(
                        "Mail account not found: " + accountId));
    }

    private void recordAudit(
            Long actorId,
            String action,
            Long entityId,
            Long groupId,
            Map<String, Object> previousValue,
            Map<String, Object> newValue,
            Instant occurredAt) {
        try {
            auditLogRecorder.record(new AuditEvent(
                    actorId,
                    action,
                    AuditEntityTypes.MAIL_FILTER,
                    entityId,
                    groupId,
                    previousValue,
                    newValue,
                    occurredAt));
        } catch (RuntimeException ignored) {
            // Un fallo de auditoría nunca altera la operación administrativa.
        }
    }

    private static Map<String, Object> values(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private record AuthorizedFilter(
            AuthorizationContext context, MailFilter filter, MailAccount account) {
    }
}
