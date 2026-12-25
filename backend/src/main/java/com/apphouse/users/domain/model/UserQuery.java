package com.apphouse.users.domain.model;

import java.util.Set;

/**
 * Criterio de listado y conteo de usuarios visibles para un actor.
 */
public record UserQuery(
        UserStatus status,
        Set<Long> visibleGroupIds,
        boolean includeWithoutGroup,
        Long groupId) {

    public UserQuery {
        visibleGroupIds = visibleGroupIds == null ? Set.of() : Set.copyOf(visibleGroupIds);
    }
}
