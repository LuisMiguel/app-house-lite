package com.apphouse.groups.api.dto;

import java.time.Instant;

/**
 * Representación pública de un grupo.
 */
public record GroupResponse(
        Long id,
        String name,
        String description,
        Long parentId,
        Instant createdAt,
        int version) {
}
