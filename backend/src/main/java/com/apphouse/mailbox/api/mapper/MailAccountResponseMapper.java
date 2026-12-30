package com.apphouse.mailbox.api.mapper;

import com.apphouse.mailbox.api.dto.MailAccountPageResponse;
import com.apphouse.mailbox.api.dto.MailAccountResponse;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountPage;
import org.springframework.stereotype.Component;

/**
 * Traduce modelos de dominio de cuentas de correo a DTOs públicos, sin exponer nunca el token.
 */
@Component
public class MailAccountResponseMapper {

    public MailAccountResponse toResponse(MailAccount account) {
        return new MailAccountResponse(
                account.id(),
                account.name(),
                account.email(),
                account.description(),
                account.groupId(),
                account.status(),
                account.connectedAt(),
                account.lastErrorAt(),
                account.lastErrorMessage(),
                account.createdAt(),
                account.version());
    }

    public MailAccountPageResponse toPageResponse(MailAccountPage page) {
        return new MailAccountPageResponse(
                page.content().stream().map(this::toResponse).toList(),
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages());
    }
}
