package com.apphouse.mailbox.domain.port.out;

/**
 * Puerto para comprobar si una cuenta tiene filtros de correo (incluidas las filas eliminadas
 * lógicamente, porque la FK las conserva) que impiden eliminarla. Implementado por el módulo
 * {@code mailfilters} (HIST-021, RSK-144).
 */
public interface MailFilterUsagePort {

    boolean hasFilters(Long accountId);
}
