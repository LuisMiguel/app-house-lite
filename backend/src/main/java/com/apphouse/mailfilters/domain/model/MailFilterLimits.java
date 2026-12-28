package com.apphouse.mailfilters.domain.model;

/**
 * Límites efectivos del módulo de filtros expuestos para validación en cliente: periodicidad
 * mínima y longitud máxima de regex. No expone timeout ni secretos.
 */
public record MailFilterLimits(int minPeriodicityMinutes, int regexMaxLength) {

    public MailFilterLimits {
        if (minPeriodicityMinutes < 1) {
            throw new IllegalArgumentException(
                    "Minimum periodicity minutes must be at least 1");
        }
        if (regexMaxLength < 1) {
            throw new IllegalArgumentException("Regex maximum length must be at least 1");
        }
    }
}
