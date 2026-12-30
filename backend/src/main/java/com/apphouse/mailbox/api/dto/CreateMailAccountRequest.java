package com.apphouse.mailbox.api.dto;

import com.apphouse.mailbox.api.validation.ValidEmail;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code POST /api/v1/mailbox/accounts}. {@code email} es obligatorio y {@code
 * description} opcional.
 */
public record CreateMailAccountRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 320) @ValidEmail String email,
        @Size(max = 500) String description,
        @NotNull Long groupId) {
}
