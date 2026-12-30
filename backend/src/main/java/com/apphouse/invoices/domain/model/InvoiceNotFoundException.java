package com.apphouse.invoices.domain.model;

/**
 * Factura inexistente o fuera del alcance visible del actor.
 */
public class InvoiceNotFoundException extends RuntimeException {

    public InvoiceNotFoundException(String message) {
        super(message);
    }
}
