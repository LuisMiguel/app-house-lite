package com.apphouse.invoices.domain.model;

/**
 * Tipo de factura soportado. Java puro.
 */
public enum InvoiceType {
    ELECTRICITY,
    WATER,
    WASTE;

    public String code() {
        return name();
    }
}
