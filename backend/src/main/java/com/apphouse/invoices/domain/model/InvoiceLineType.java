package com.apphouse.invoices.domain.model;

/**
 * Tipos de línea de una factura. Java puro.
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
    INVOICE_TOTAL,
    WATER_CONSUMPTION,
    METER_CANON,
    SUPPLY_CONNECTION,
    WATER_SUBTOTAL,
    WATER_VAT,
    WATER_TOTAL,
    WASTE_COLLECTION,
    WASTE_TOTAL,
    TOTAL_TO_PAY;

    public String code() {
        return name();
    }
}
