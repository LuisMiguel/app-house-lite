package com.apphouse.users.api.dto;

import com.apphouse.users.domain.model.ModuleRole;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

/**
 * Cuerpo de {@code POST /api/v1/users/{id}/approve}: grupo obligatorio y mapa opcional
 * módulo-rol.
 */
public record ApproveUserRequest(
        @NotNull Long groupId,
        Map<String, @NotNull ModuleRole> modules) {
}
