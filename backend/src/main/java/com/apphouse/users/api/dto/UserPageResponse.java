package com.apphouse.users.api.dto;

import java.util.List;

/**
 * Página de usuarios con metadatos de paginación.
 */
public record UserPageResponse(
        List<UserResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public UserPageResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
