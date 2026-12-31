package com.apphouse.invoices.domain.model;

/**
 * Proveedor de facturas soportado. Java puro.
 */
public enum InvoiceSupplier {
    IBERDROLA,
    AQUALIA;

    public String code() {
        return name();
    }
}
