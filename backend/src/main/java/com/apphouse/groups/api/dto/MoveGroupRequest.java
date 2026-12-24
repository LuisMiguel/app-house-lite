package com.apphouse.groups.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Cuerpo de {@code PUT /api/v1/groups/{id}/parent}.
 */
public record MoveGroupRequest(
        @NotNull Long parentId,
        @NotNull @Min(0) Integer version) {
}
