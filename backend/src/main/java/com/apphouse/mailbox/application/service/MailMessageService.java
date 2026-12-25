package com.apphouse.mailbox.application.service;

import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailMessageDetail;
import com.apphouse.mailbox.domain.model.MailMessageFilter;
import com.apphouse.mailbox.domain.model.MailMessageNotFoundException;
import com.apphouse.mailbox.domain.model.MailMessagePage;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.in.MailMessageUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.modules.domain.model.DeclaredModule;

/**
 * Caso de uso de consulta de correos sincronizados y detalle con adjuntos, aplicando autorización,
 * alcance de la cuenta propietaria y filtros paginados. Java puro.
 */
public class MailMessageService implements MailMessageUseCase {

    private static final String MODULE_CODE = DeclaredModule.MAILBOX.code();

    private final MailMessageRepository mailMessageRepository;
    private final MailAccountRepository mailAccountRepository;
    private final AuthorizationUseCase authorization;

    public MailMessageService(
            MailMessageRepository mailMessageRepository,
            MailAccountRepository mailAccountRepository,
            AuthorizationUseCase authorization) {
        this.mailMessageRepository = mailMessageRepository;
        this.mailAccountRepository = mailAccountRepository;
        this.authorization = authorization;
    }

    @Override
    public MailMessagePage listMessages(
            String actorEmail, Long accountId, MailMessageFilter filter, int page, int size) {
        AuthorizationContext context = authorization.authorizeModule(actorEmail, MODULE_CODE);
        authorization.requireScopeAvailable(context);
        MailAccount account = requireAccount(accountId);
        authorization.requireElementInScope(context, account.groupId());
        MailMessageFilter effectiveFilter = filter == null ? MailMessageFilter.empty() : filter;
        return mailMessageRepository.findPage(accountId, effectiveFilter, page, size);
    }

    @Override
    public MailMessageDetail getMessage(String actorEmail, Long messageId) {
        AuthorizationContext context = authorization.authorizeModule(actorEmail, MODULE_CODE);
        authorization.requireScopeAvailable(context);
        if (messageId == null) {
            throw new MailMessageNotFoundException("Mail message id is required");
        }
        MailMessageRecord message = mailMessageRepository.findById(messageId)
                .orElseThrow(() -> new MailMessageNotFoundException(
                        "Mail message not found: " + messageId));
        MailAccount account = mailAccountRepository.findById(message.accountId())
                .orElseThrow(() -> new MailMessageNotFoundException(
                        "Mail message account not found: " + messageId));
        authorization.requireElementInScope(context, account.groupId());
        return new MailMessageDetail(
                message, mailMessageRepository.findAttachmentsByMessageId(message.id()));
    }

    private MailAccount requireAccount(Long accountId) {
        if (accountId == null) {
            throw new MailAccountNotFoundException("Mail account id is required");
        }
        return mailAccountRepository.findById(accountId)
                .orElseThrow(() -> new MailAccountNotFoundException(
                        "Mail account not found: " + accountId));
    }
}
