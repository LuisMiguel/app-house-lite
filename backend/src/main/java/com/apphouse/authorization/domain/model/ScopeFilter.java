package com.apphouse.authorization.domain.model;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Filtro en memoria reutilizable para elementos asociados a grupos. Aplica la misma condición que
 * la especificación JPA: el grupo propietario pertenece a los grupos visibles o el elemento no
 * tiene grupo y el alcance incluye la raíz. Java puro.
 */
public class ScopeFilter {

    public <T> Predicate<T> byGroup(Function<T, Long> ownerGroupId, AccessScope scope) {
        Objects.requireNonNull(ownerGroupId, "ownerGroupId must not be null");
        Objects.requireNonNull(scope, "scope must not be null");
        return element -> isVisible(ownerGroupId.apply(element), scope);
    }

    public boolean isVisible(Long ownerGroupId, AccessScope scope) {
        Objects.requireNonNull(scope, "scope must not be null");
        if (ownerGroupId == null) {
            return scope.includesRoot();
        }
        return scope.containsGroup(ownerGroupId);
    }
}
