package com.apphouse.mailfilters.domain.model;

/**
 * Comando inmutable para crear un filtro de correo en una cuenta. El filtro se crea siempre
 * inactivo; {@code description} es opcional.
 */
public record CreateMailFilterCommand(
        String name,
        String description,
        Long accountId,
        MailFilterCriteria criteria,
        String processorCode,
        int periodicityMinutes) {
}
