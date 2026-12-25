package com.apphouse.authorization.infrastructure.persistence;

import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import java.util.Set;
import org.springframework.data.jpa.domain.Specification;

/**
 * Especificación JPA reutilizable para filtrar consultas de elementos asociados a un grupo: el
 * grupo propietario está en el subárbol visible o el elemento no tiene grupo y el alcance incluye
 * la raíz. Si no hay grupos visibles ni se incluyen no agrupados, produce una disyunción falsa.
 */
public final class GroupScopeSpecification {

    private GroupScopeSpecification() {
    }

    public static <T> Specification<T> withinScope(
            String groupAttribute, Set<Long> visibleGroupIds, boolean includeUngrouped) {
        Set<Long> visibleIds = visibleGroupIds == null ? Set.of() : visibleGroupIds;
        return (root, query, criteriaBuilder) -> {
            Path<Long> groupPath = root.<Long>get(groupAttribute);
            Predicate inVisibleGroups = visibleIds.isEmpty()
                    ? criteriaBuilder.disjunction()
                    : groupPath.in(visibleIds);
            Predicate ungrouped = includeUngrouped
                    ? criteriaBuilder.isNull(groupPath)
                    : criteriaBuilder.disjunction();
            return criteriaBuilder.or(inVisibleGroups, ungrouped);
        };
    }
}
