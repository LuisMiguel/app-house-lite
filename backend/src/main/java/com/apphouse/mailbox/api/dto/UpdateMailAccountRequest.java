package com.apphouse.mailbox.api.dto;

import com.apphouse.mailbox.domain.model.MailAccountStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code PUT /api/v1/mailbox/accounts/{id}}. {@code status} opcional conserva el estado.
 * No declara {@code email}: el email no es modificable tras el alta.
 */
public record UpdateMailAccountRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description,
        MailAccountStatus status,
        @NotNull @Min(0) Integer version) {
}
