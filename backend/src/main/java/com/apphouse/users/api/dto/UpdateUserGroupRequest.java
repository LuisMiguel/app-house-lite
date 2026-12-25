package com.apphouse.users.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Cuerpo de {@code PUT /api/v1/users/{id}/group}.
 */
public record UpdateUserGroupRequest(
        @NotNull Long groupId,
        @NotNull @Min(0) Integer version) {
}
