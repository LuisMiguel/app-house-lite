package com.apphouse.mailfilters.domain.model;

/**
 * Comando inmutable para modificar los datos editables de un filtro de correo con la versión
 * esperada por el cliente. No altera el estado activo ni el borrado lógico.
 */
public record UpdateMailFilterCommand(
        String name,
        String description,
        Long accountId,
        MailFilterCriteria criteria,
        String processorCode,
        int periodicityMinutes,
        int version) {
}
