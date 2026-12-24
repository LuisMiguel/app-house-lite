package com.apphouse.users.api.dto;

import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;
import java.util.List;

/**
 * Detalle de un usuario con su versión y el rol efectivo en cada módulo activo.
 */
public record UserDetailResponse(
        Long id,
        String email,
        String firstName,
        String lastName,
        UserStatus status,
        Long groupId,
        Instant createdAt,
        Instant approvedAt,
        int version,
        List<UserModuleResponse> modules) {

    public UserDetailResponse {
        modules = modules == null ? List.of() : List.copyOf(modules);
    }
}
