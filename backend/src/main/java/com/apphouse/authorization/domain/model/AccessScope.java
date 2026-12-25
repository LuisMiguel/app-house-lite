package com.apphouse.authorization.domain.model;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Alcance efectivo del actor: grupos visibles de su subárbol y si el alcance incluye el grupo raíz.
 * Los elementos sin grupo solo son visibles cuando {@code includesRoot} es {@code true}. Java puro.
 */
public record AccessScope(Set<Long> visibleGroupIds, boolean includesRoot) {

    public AccessScope {
        visibleGroupIds = visibleGroupIds == null
                ? Set.of()
                : Collections.unmodifiableSet(new LinkedHashSet<>(visibleGroupIds));
    }

    public static AccessScope empty() {
        return new AccessScope(Set.of(), false);
    }

    public boolean containsGroup(Long groupId) {
        return groupId != null && visibleGroupIds.contains(groupId);
    }
}
