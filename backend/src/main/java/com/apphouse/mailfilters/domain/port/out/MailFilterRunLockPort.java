package com.apphouse.mailfilters.domain.port.out;

import java.util.Optional;

/**
 * Puerto de bloqueo distribuido por filtro para ejecución de filtros. El intento no es bloqueante:
 * devuelve vacío si el bloqueo está ocupado.
 */
public interface MailFilterRunLockPort {

    Optional<MailFilterRunLock> tryLock(Long filterId);
}
