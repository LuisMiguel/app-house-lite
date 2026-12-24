package com.apphouse.modules.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code PUT /api/v1/modules/{code}}. El código no forma parte del cuerpo: es inmutable.
 */
public record UpdateModuleRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description,
        @NotNull Boolean active,
        @NotNull @Min(0) Integer version) {
}
