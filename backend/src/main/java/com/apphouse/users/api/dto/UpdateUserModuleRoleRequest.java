package com.apphouse.users.api.dto;

import com.apphouse.users.domain.model.ModuleRole;
import jakarta.validation.constraints.NotNull;

/**
 * Cuerpo de {@code PUT /api/v1/users/{id}/modules/{moduleCode}/role}.
 */
public record UpdateUserModuleRoleRequest(@NotNull ModuleRole role) {
}
