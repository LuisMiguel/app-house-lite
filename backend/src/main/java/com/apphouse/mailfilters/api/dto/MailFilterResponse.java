package com.apphouse.mailfilters.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Representación pública de un filtro de correo, con el grupo propietario de su cuenta. Expone
 * solo si hay contraseña de procesado configurada, nunca su valor ni su cifrado.
 */
public record MailFilterResponse(
        Long id,
        String name,
        String description,
        Long accountId,
        Long groupId,
        MailFilterCriteriaDto criteria,
        String processorCode,
        @Schema(description = "Indica si el filtro tiene contraseña de procesado configurada")
        boolean hasProcessorPassword,
        int periodicityMinutes,
        boolean active,
        Instant createdAt,
        int version) {
}
