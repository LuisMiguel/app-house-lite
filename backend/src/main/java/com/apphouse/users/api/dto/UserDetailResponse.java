package com.apphouse.users.api.dto;

import com.apphouse.users.domain.model.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;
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
        @Schema(description = "Fecha del último acceso; null si el usuario nunca ha accedido")
        Instant lastAccessAt,
        int version,
        List<UserModuleResponse> modules) {

    public UserDetailResponse {
        modules = modules == null ? List.of() : List.copyOf(modules);
    }
}
