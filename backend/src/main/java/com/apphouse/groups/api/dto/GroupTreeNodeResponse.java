package com.apphouse.groups.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Nodo del árbol visible de grupos con sus hijos anidados.
 */
public record GroupTreeNodeResponse(
        Long id,
        String name,
        String description,
        Long parentId,
        Instant createdAt,
        int version,
        List<GroupTreeNodeResponse> children) {

    public GroupTreeNodeResponse {
        children = children == null ? List.of() : List.copyOf(children);
    }
}
