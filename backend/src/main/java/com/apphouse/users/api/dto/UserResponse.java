package com.apphouse.users.api.dto;

import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;

/**
 * Representación pública de un usuario en el listado de administración.
 */
public record UserResponse(
        Long id,
        String email,
        String firstName,
        String lastName,
        UserStatus status,
        Long groupId,
        Instant createdAt,
        Instant approvedAt,
        int version) {
}
