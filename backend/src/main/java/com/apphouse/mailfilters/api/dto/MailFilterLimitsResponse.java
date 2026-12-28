package com.apphouse.mailfilters.api.dto;

/**
 * Límites efectivos del módulo de filtros para validación en cliente: periodicidad mínima en
 * minutos y longitud máxima de regex.
 */
public record MailFilterLimitsResponse(
        int minPeriodicityMinutes,
        int regexMaxLength) {
}
