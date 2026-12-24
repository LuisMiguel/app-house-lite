package com.apphouse.groups.api.dto;

import java.util.List;

/**
 * Página de usuarios de un grupo con metadatos de paginación.
 */
public record GroupUserPageResponse(
        List<GroupUserResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public GroupUserPageResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
