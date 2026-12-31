package com.apphouse.invoices.domain.model;

/**
 * Datos de factura inválidos o extracción no concluyente.
 */
public class InvalidInvoiceException extends RuntimeException {

    public InvalidInvoiceException(String message) {
        super(message);
    }
}
