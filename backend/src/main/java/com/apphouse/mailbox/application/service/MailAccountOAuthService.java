package com.apphouse.mailbox.application.service;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.AuthorizeResult;
import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountEmailDuplicatedException;
import com.apphouse.mailbox.domain.model.MailAccountEmailMismatchException;
import com.apphouse.mailbox.domain.model.MailAccountErrorReasons;
import com.apphouse.mailbox.domain.model.MailAccountInvalidStateException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.OAuthCallbackResult;
import com.apphouse.mailbox.domain.model.OAuthResult;
import com.apphouse.mailbox.domain.model.OAuthState;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.port.in.MailAccountOAuthUseCase;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.OAuthRedirectPort;
import com.apphouse.mailbox.domain.port.out.OAuthStateSession;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.modules.domain.model.DeclaredModule;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Caso de uso del flujo OAuth2 propio de conexión de cuentas de correo con Google. Java puro:
 * consume el {@code state} de un solo uso, intercambia el código, cifra el token, valida email y
 * alcance, actualiza estados/auditoría y construye siempre una redirección cerrada al frontend.
 */
public class MailAccountOAuthService implements MailAccountOAuthUseCase {

    private static final Logger log = LoggerFactory.getLogger(MailAccountOAuthService.class);
    private static final String GMAIL_READONLY_SCOPE =
            "https://www.googleapis.com/auth/gmail.readonly";
    private static final String ACCESS_DENIED = "access_denied";

    private final MailAccountRepository mailAccountRepository;
    private final OAuthStateSession oauthStateSession;
    private final GoogleOAuthPort googleOAuthPort;
    private final TokenCipher tokenCipher;
    private final OAuthRedirectPort oauthRedirectPort;
    private final AuthorizationUseCase authorization;
    private final AuditLogRecorder auditLogRecorder;
    private final Clock clock;

    public MailAccountOAuthService(
            MailAccountRepository mailAccountRepository,
            OAuthStateSession oauthStateSession,
            GoogleOAuthPort googleOAuthPort,
            TokenCipher tokenCipher,
            OAuthRedirectPort oauthRedirectPort,
            AuthorizationUseCase authorization,
            AuditLogRecorder auditLogRecorder,
            Clock clock) {
        this.mailAccountRepository = mailAccountRepository;
        this.oauthStateSession = oauthStateSession;
        this.googleOAuthPort = googleOAuthPort;
        this.tokenCipher = tokenCipher;
        this.oauthRedirectPort = oauthRedirectPort;
        this.authorization = authorization;
        this.auditLogRecorder = auditLogRecorder;
        this.clock = clock;
    }

    @Override
    public AuthorizeResult authorize(String actorEmail, Long accountId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.MAILBOX.code());
        MailAccount account = requireAccount(accountId);
        authorization.requireElementInScope(context, account.groupId());
        authorization.requireWrite(context);
        if (account.status() == MailAccountStatus.DISABLED) {
            throw new MailAccountInvalidStateException(
                    "A DISABLED mail account cannot start an authorization flow");
        }
        String state = oauthStateSession.createState(account.id(), context.actor().id());
        return new AuthorizeResult(googleOAuthPort.authorizationUrl(state));
    }

    @Override
    public OAuthCallbackResult handleCallback(String state, String code, String error) {
        Instant now = clock.instant();
        Optional<OAuthState> storedState = oauthStateSession.consumeState(state);
        if (storedState.isEmpty()) {
            log.warn("Mailbox OAuth callback received an invalid, expired or foreign state");
            return result(OAuthResult.ERROR, null);
        }
        OAuthState oauthState = storedState.get();
        Long accountId = oauthState.accountId();
        Long actorId = oauthState.actorId();
        MailAccount account = accountId == null
                ? null
                : mailAccountRepository.findById(accountId).orElse(null);

        if (ACCESS_DENIED.equals(error)) {
            MailAccountStatus status = account == null ? null : account.status();
            auditError(actorId, accountId, account, status, status,
                    MailAccountErrorReasons.USER_DENIED, now);
            return result(OAuthResult.DENIED, accountId);
        }

        if (hasText(error)
                || !hasText(code)
                || account == null
                || account.status() == MailAccountStatus.DISABLED) {
            return fail(actorId, accountId, account,
                    MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR, now);
        }

        OAuthTokens tokens;
        try {
            tokens = googleOAuthPort.exchangeAuthorizationCode(code);
        } catch (GoogleAuthRejectedException ex) {
            return fail(actorId, accountId, account,
                    MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED, now);
        } catch (RuntimeException ex) {
            return fail(actorId, accountId, account,
                    MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR, now);
        }
        if (tokens == null
                || !hasText(tokens.accessToken())
                || !hasText(tokens.refreshToken())
                || !hasReadOnlyScope(tokens.scope())) {
            return fail(actorId, accountId, account,
                    MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR, now);
        }

        String email;
        try {
            email = googleOAuthPort.fetchProfileEmail(tokens.accessToken());
        } catch (GoogleAuthRejectedException ex) {
            return fail(actorId, accountId, account,
                    MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED, now);
        } catch (RuntimeException ex) {
            return fail(actorId, accountId, account,
                    MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR, now);
        }
        if (!hasText(email)) {
            return fail(actorId, accountId, account,
                    MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR, now);
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        Optional<MailAccount> existing = mailAccountRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existing.isPresent() && !existing.get().id().equals(account.id())) {
            return errorKeepingConnection(
                    actorId, account, MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_DUPLICATED, now);
        }
        if (account.email() != null && !account.email().equalsIgnoreCase(normalizedEmail)) {
            return errorKeepingConnection(
                    actorId, account, MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_MISMATCH, now);
        }

        String encrypted;
        try {
            encrypted = tokenCipher.encrypt(tokens.refreshToken());
        } catch (RuntimeException ex) {
            return fail(actorId, accountId, account,
                    MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR, now);
        }
        MailAccount connected;
        try {
            connected = account.markConnected(normalizedEmail, encrypted, now);
        } catch (MailAccountEmailMismatchException ex) {
            return errorKeepingConnection(
                    actorId, account, MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_MISMATCH, now);
        }
        try {
            MailAccount saved = mailAccountRepository.save(connected);
            recordAudit(
                    actorId,
                    AuditActions.MAIL_ACCOUNT_CONNECTED,
                    saved.id(),
                    saved.groupId(),
                    statuses(account.status()),
                    statuses(saved.status()),
                    now);
            return result(OAuthResult.CONNECTED, accountId);
        } catch (MailAccountEmailDuplicatedException ex) {
            return errorKeepingConnection(
                    actorId, account, MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_DUPLICATED, now);
        }
    }

    private MailAccount requireAccount(Long accountId) {
        if (accountId == null) {
            throw new MailAccountNotFoundException("Mail account id is required");
        }
        return mailAccountRepository.findById(accountId)
                .orElseThrow(() -> new MailAccountNotFoundException(
                        "Mail account not found: " + accountId));
    }

    private MailAccount markError(MailAccount account, String reason, Instant now) {
        if (account == null || account.status() == MailAccountStatus.DISABLED) {
            return account;
        }
        return mailAccountRepository.save(account.markError(reason, now));
    }

    private OAuthCallbackResult fail(
            Long actorId, Long accountId, MailAccount account, String reason, Instant now) {
        log.warn(
                "Mailbox OAuth callback failed for account id={} reason={}", accountId, reason);
        MailAccount updated = markError(account, reason, now);
        MailAccount audited = updated != null ? updated : account;
        MailAccountStatus previousStatus = account == null ? null : account.status();
        MailAccountStatus resultingStatus = audited == null ? null : audited.status();
        auditError(actorId, accountId, audited, previousStatus, resultingStatus, reason, now);
        return result(OAuthResult.ERROR, accountId);
    }

    private OAuthCallbackResult errorKeepingConnection(
            Long actorId, MailAccount account, String reason, Instant now) {
        MailAccount updated = mailAccountRepository.save(account.recordError(reason, now));
        auditError(
                actorId,
                account.id(),
                updated,
                account.status(),
                updated.status(),
                reason,
                now);
        return result(OAuthResult.ERROR, account.id());
    }

    private OAuthCallbackResult result(OAuthResult result, Long accountId) {
        return new OAuthCallbackResult(
                result, accountId, oauthRedirectPort.redirect(result, accountId));
    }

    private void auditError(
            Long actorId,
            Long accountId,
            MailAccount account,
            MailAccountStatus previousStatus,
            MailAccountStatus resultingStatus,
            String reason,
            Instant now) {
        Map<String, Object> previous = previousStatus == null ? null : statuses(previousStatus);
        Map<String, Object> next = new LinkedHashMap<>();
        if (resultingStatus != null) {
            next.put("status", resultingStatus.name());
        }
        next.put("reason", reason);
        recordAudit(
                actorId,
                AuditActions.MAIL_ACCOUNT_ERROR,
                accountId,
                account == null ? null : account.groupId(),
                previous,
                next,
                now);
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
                    AuditEntityTypes.MAIL_ACCOUNT,
                    entityId,
                    groupId,
                    previousValue,
                    newValue,
                    occurredAt));
        } catch (RuntimeException ignored) {
            // Un fallo de auditoría nunca altera el resultado del callback (CA14).
        }
    }

    private static Map<String, Object> statuses(MailAccountStatus status) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("status", status.name());
        return map;
    }

    private static boolean hasReadOnlyScope(String scope) {
        if (!hasText(scope)) {
            return false;
        }
        for (String granted : scope.trim().split("\\s+")) {
            if (GMAIL_READONLY_SCOPE.equals(granted)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
