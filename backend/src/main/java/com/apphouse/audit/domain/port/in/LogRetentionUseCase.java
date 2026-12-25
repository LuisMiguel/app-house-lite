package com.apphouse.audit.domain.port.in;

import com.apphouse.audit.domain.model.PurgeResult;

/**
 * Caso de uso de retención de registros de acceso y auditoría.
 */
public interface LogRetentionUseCase {

    PurgeResult purge();
}
