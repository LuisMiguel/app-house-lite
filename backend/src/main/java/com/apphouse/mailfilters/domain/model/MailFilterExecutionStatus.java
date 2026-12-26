package com.apphouse.mailfilters.domain.model;

/**
 * Estado de la ejecución de un filtro sobre un correo. Java puro.
 */
public enum MailFilterExecutionStatus {
    PENDING,
    PROCESSED,
    ERROR,
    FAILED
}
