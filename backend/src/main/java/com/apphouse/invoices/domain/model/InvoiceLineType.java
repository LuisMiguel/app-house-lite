package com.apphouse.invoices.domain.model;

/**
 * Tipos de línea de una factura eléctrica. Java puro.
 */
public enum InvoiceLineType {
    POWER_PEAK,
    POWER_VALLEY,
    POWER_TOTAL,
    ENERGY_CONSUMPTION,
    ENERGY_DISCOUNT,
    REGULATED_BONO_SOCIAL,
    ELECTRICITY_TAX,
    ENERGY_TOTAL,
    SERVICE_METER_RENTAL,
    SERVICE_EMERGENCY_ELECTRIC,
    SERVICE_SMART_HOME,
    SERVICES_TOTAL,
    SUBTOTAL,
    VAT,
    INVOICE_TOTAL;

    public String code() {
        return name();
    }
}
