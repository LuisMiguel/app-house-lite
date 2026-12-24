package com.apphouse.groups.domain.model;

import java.util.List;

/**
 * Página de usuarios de un grupo con los metadatos de paginación.
 */
public record GroupUserPage(
        List<GroupUserSummary> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public GroupUserPage {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
