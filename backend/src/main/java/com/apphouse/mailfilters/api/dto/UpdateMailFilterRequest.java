package com.apphouse.mailfilters.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code PUT /api/v1/mail-filters/{id}} con la versión leída previamente.
 */
public record UpdateMailFilterRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description,
        @NotNull Long accountId,
        @NotNull @Valid MailFilterCriteriaDto criteria,
        @NotBlank @Size(max = 64) String processorCode,
        @NotNull @Min(1) Integer periodicityMinutes,
        @NotNull @Min(0) Integer version) {
}
