package com.apphouse.users.domain.model;

import java.util.List;

/**
 * Detalle de un usuario con la lista de módulos y su rol efectivo.
 */
public record UserDetail(User user, List<UserModuleEntry> modules) {

    public UserDetail {
        if (user == null) {
            throw new IllegalArgumentException("User is required");
        }
        modules = modules == null ? List.of() : List.copyOf(modules);
    }
}
