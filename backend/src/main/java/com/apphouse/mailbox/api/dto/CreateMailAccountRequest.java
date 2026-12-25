package com.apphouse.mailbox.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code POST /api/v1/mailbox/accounts}.
 */
public record CreateMailAccountRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull Long groupId) {
}
