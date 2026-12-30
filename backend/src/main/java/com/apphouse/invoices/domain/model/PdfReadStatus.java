package com.apphouse.invoices.domain.model;

/**
 * Estado tipado de la lectura de texto de un PDF. Java puro.
 */
public enum PdfReadStatus {
    READY,
    PASSWORD_REQUIRED,
    PASSWORD_INVALID,
    TEXT_UNAVAILABLE
}
