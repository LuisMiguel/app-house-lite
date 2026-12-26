package com.apphouse.mailfilters.api.dto;

import jakarta.validation.Valid;

/**
 * Criterios sobre los adjuntos de un correo (nombre y tipo MIME); al menos uno debe estar presente.
 */
public record AttachmentCriteriaDto(
        @Valid TextCriterionDto filename,
        @Valid TextCriterionDto mimeType) {
}
