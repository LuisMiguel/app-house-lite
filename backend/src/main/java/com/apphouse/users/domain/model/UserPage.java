package com.apphouse.users.domain.model;

import java.util.List;

/**
 * Página de usuarios con metadatos de paginación.
 */
public record UserPage(
        List<User> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public UserPage {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
