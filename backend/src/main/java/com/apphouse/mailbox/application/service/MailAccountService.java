package com.apphouse.mailbox.application.service;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.CreateMailAccountCommand;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountHasDataException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountPage;
import com.apphouse.mailbox.domain.model.MailAccountQuery;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.UpdateMailAccountCommand;
import com.apphouse.mailbox.domain.port.in.MailAccountUseCase;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAccountUsagePort;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.modules.domain.model.DeclaredModule;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Caso de uso de gestión de cuentas de correo. Java puro: delega la autorización en el motor
 * transversal y expone solo modelos de dominio.
 */
public class MailAccountService implements MailAccountUseCase {

    private static final Logger log = LoggerFactory.getLogger(MailAccountService.class);

    private final MailAccountRepository mailAccountRepository;
    private final MailAccountUsagePort mailAccountUsagePort;
    private final TokenCipher tokenCipher;
    private final GoogleOAuthPort googleOAuthPort;
    private final AuthorizationUseCase authorization;
    private final AuditLogRecorder auditLogRecorder;
    private final Clock clock;

    public MailAccountService(
            MailAccountRepository mailAccountRepository,
            MailAccountUsagePort mailAccountUsagePort,
            TokenCipher tokenCipher,
            GoogleOAuthPort googleOAuthPort,
            AuthorizationUseCase authorization,
            AuditLogRecorder auditLogRecorder,
            Clock clock) {
        this.mailAccountRepository = mailAccountRepository;
        this.mailAccountUsagePort = mailAccountUsagePort;
        this.tokenCipher = tokenCipher;
        this.googleOAuthPort = googleOAuthPort;
        this.authorization = authorization;
        this.auditLogRecorder = auditLogRecorder;
        this.clock = clock;
    }

    @Override
    public MailAccount createAccount(String actorEmail, CreateMailAccountCommand command) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.MAILBOX.code());
        authorization.requireGroupInScope(context, command.groupId());
        authorization.requireWrite(context);
        MailAccount account = new MailAccount(
                null,
                command.name(),
                command.email(),
                command.description(),
                command.groupId(),
                MailAccountStatus.PENDING_AUTH,
                null,
                null,
                null,
                null,
                clock.instant(),
                0);
        MailAccount saved = mailAccountRepository.save(account);
        recordAudit(
                context.actor().id(),
                AuditActions.MAIL_ACCOUNT_CREATED,
                saved.id(),
                saved.groupId(),
                null,
                values(
                        "name", saved.name(),
                        "groupId", saved.groupId(),
                        "status", saved.status().name()),
                clock.instant());
        return saved;
    }

    @Override
    public MailAccountPage listAccounts(String actorEmail, MailAccountQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Mail account query is required");
        }
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.MAILBOX.code());
        authorization.requireScopeAvailable(context);
        return mailAccountRepository.findVisiblePage(
                context.scope().visibleGroupIds(), query.page(), query.size());
    }

    @Override
    public MailAccount getAccount(String actorEmail, Long accountId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.MAILBOX.code());
        MailAccount account = requireAccount(accountId);
        authorization.requireElementInScope(context, account.groupId());
        return account;
    }

    @Override
    public MailAccount updateAccount(
            String actorEmail, Long accountId, UpdateMailAccountCommand command) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.MAILBOX.code());
        MailAccount target = requireAccount(accountId);
        authorization.requireElementInScope(context, target.groupId());
        authorization.requireWrite(context);
        MailAccount updated = target.withDetails(
                command.name(), command.description(), command.status(), command.version());
        MailAccount saved = mailAccountRepository.save(updated);
        recordAudit(
                context.actor().id(),
                AuditActions.MAIL_ACCOUNT_UPDATED,
                saved.id(),
                saved.groupId(),
                values(
                        "name", target.name(),
                        "status", target.status().name()),
                values(
                        "name", saved.name(),
                        "status", saved.status().name()),
                clock.instant());
        return saved;
    }

    @Override
    public void deleteAccount(String actorEmail, Long accountId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.MAILBOX.code());
        MailAccount target = requireAccount(accountId);
        authorization.requireElementInScope(context, target.groupId());
        authorization.requireWrite(context);
        if (mailAccountUsagePort.hasData(target.id())) {
            throw new MailAccountHasDataException(
                    "Mail account has synchronized mail or filters and cannot be deleted: "
                            + target.id());
        }
        revokeTokenBestEffort(target);
        mailAccountRepository.deleteById(target.id());
        recordAudit(
                context.actor().id(),
                AuditActions.MAIL_ACCOUNT_DELETED,
                target.id(),
                target.groupId(),
                values(
                        "name", target.name(),
                        "groupId", target.groupId(),
                        "status", target.status().name()),
                null,
                clock.instant());
    }

    private MailAccount requireAccount(Long accountId) {
        if (accountId == null) {
            throw new MailAccountNotFoundException("Mail account id is required");
        }
        return mailAccountRepository.findById(accountId)
                .orElseThrow(() -> new MailAccountNotFoundException(
                        "Mail account not found: " + accountId));
    }

    private void revokeTokenBestEffort(MailAccount account) {
        if (!account.hasRefreshToken()) {
            return;
        }
        try {
            String token = tokenCipher.decrypt(account.refreshTokenEncrypted());
            googleOAuthPort.revokeToken(token);
        } catch (RuntimeException ex) {
            log.warn(
                    "Failed to revoke Gmail token for mail account id={} cause={}",
                    account.id(),
                    ex.getClass().getSimpleName());
        }
    }

    private void recordAudit(
            Long actorId,
            String action,
            Long entityId,
            Long groupId,
            Map<String, Object> previousValue,
            Map<String, Object> newValue,
            java.time.Instant occurredAt) {
        try {
            auditLogRecorder.record(new AuditEvent(
                    actorId,
                    action,
                    AuditEntityTypes.MAIL_ACCOUNT,
                    entityId,
                    groupId,
                    previousValue,
                    newValue,
                    occurredAt));
        } catch (RuntimeException ignored) {
            // Un fallo de auditoría nunca altera la operación administrativa (CA14).
        }
    }

    private static Map<String, Object> values(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
