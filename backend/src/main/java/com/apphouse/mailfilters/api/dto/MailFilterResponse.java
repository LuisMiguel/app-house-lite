package com.apphouse.mailfilters.api.dto;

import java.time.Instant;

/**
 * Representación pública de un filtro de correo, con el grupo propietario de su cuenta.
 */
public record MailFilterResponse(
        Long id,
        String name,
        String description,
        Long accountId,
        Long groupId,
        MailFilterCriteriaDto criteria,
        String processorCode,
        int periodicityMinutes,
        boolean active,
        Instant createdAt,
        int version) {
}
