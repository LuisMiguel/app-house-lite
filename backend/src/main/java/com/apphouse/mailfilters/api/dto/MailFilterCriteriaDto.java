package com.apphouse.mailfilters.api.dto;

import jakarta.validation.Valid;
import java.time.Instant;

/**
 * Criterios combinados con AND de un filtro de correo en JSON de API y de persistencia. Todos son
 * opcionales pero debe existir al menos uno; las reglas se revalidan en el dominio.
 */
public record MailFilterCriteriaDto(
        @Valid TextCriterionDto sender,
        @Valid TextCriterionDto subject,
        Boolean hasAttachment,
        @Valid AttachmentCriteriaDto attachment,
        Instant receivedFrom) {
}
