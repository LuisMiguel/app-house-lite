package com.apphouse.mailfilters.api.dto;

import com.apphouse.mailfilters.domain.model.MatchMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Criterio de texto de un filtro expuesto y aceptado por la API. Los límites específicos por
 * campo y los modos permitidos se validan en el dominio.
 */
public record TextCriterionDto(
        @NotNull MatchMode mode,
        @NotBlank @Size(max = 1000) String value) {
}
