package com.apphouse.mailbox.api.dto;

import com.apphouse.mailbox.domain.model.MailAccountStatus;
import java.time.Instant;

/**
 * Representación pública de una cuenta de correo. Nunca incluye el token de refresco.
 */
public record MailAccountResponse(
        Long id,
        String name,
        String email,
        String description,
        Long groupId,
        MailAccountStatus status,
        Instant connectedAt,
        Instant lastErrorAt,
        String lastErrorMessage,
        Instant createdAt,
        int version) {
}
