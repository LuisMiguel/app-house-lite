package com.apphouse.mailfilters.domain.port.out;

/**
 * Bloqueo distribuido por filtro para ejecución de filtros. Java puro.
 */
public interface MailFilterRunLock {

    /**
     * Libera el bloqueo. Es idempotente.
     */
    void close();
}
