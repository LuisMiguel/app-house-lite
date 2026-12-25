package com.apphouse.audit.domain.model;

/**
 * Resultado de una purga de retención: filas eliminadas de cada tabla.
 */
public record PurgeResult(long accessLogsDeleted, long auditLogsDeleted) {
}
