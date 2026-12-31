ALTER TABLE invoice
    ADD COLUMN issuer_name VARCHAR(255),
    ADD COLUMN issuer_tax_id VARCHAR(32),
    ADD COLUMN document_number VARCHAR(64),
    ADD COLUMN payment_total_amount NUMERIC(12,2);

ALTER TABLE invoice DROP CONSTRAINT ck_invoice_supplier_code;
ALTER TABLE invoice ADD CONSTRAINT ck_invoice_supplier_code
    CHECK (supplier_code IN ('IBERDROLA', 'AQUALIA'));

ALTER TABLE invoice DROP CONSTRAINT ck_invoice_invoice_type;
ALTER TABLE invoice ADD CONSTRAINT ck_invoice_invoice_type
    CHECK (invoice_type IN ('ELECTRICITY', 'WATER', 'WASTE'));

ALTER TABLE invoice_line
    ADD COLUMN limit_quantity NUMERIC(12,3),
    ADD COLUMN tax_base_amount NUMERIC(12,2),
    ADD COLUMN vat_rate NUMERIC(6,3),
    ADD COLUMN vat_amount NUMERIC(12,2),
    ADD COLUMN total_amount NUMERIC(12,2);

ALTER TABLE invoice_line ADD CONSTRAINT ck_invoice_line_vat_rate
    CHECK (vat_rate IS NULL OR (vat_rate >= 0 AND vat_rate <= 100));

ALTER TABLE invoice_line DROP CONSTRAINT ck_invoice_line_line_type;
ALTER TABLE invoice_line ADD CONSTRAINT ck_invoice_line_line_type CHECK (line_type IN (
    'POWER_PEAK', 'POWER_VALLEY', 'POWER_TOTAL',
    'ENERGY_CONSUMPTION', 'ENERGY_DISCOUNT', 'REGULATED_BONO_SOCIAL',
    'ELECTRICITY_TAX', 'ENERGY_TOTAL',
    'SERVICE_METER_RENTAL', 'SERVICE_EMERGENCY_ELECTRIC', 'SERVICE_SMART_HOME',
    'SERVICES_TOTAL',
    'SUBTOTAL', 'VAT', 'INVOICE_TOTAL',
    'WATER_CONSUMPTION', 'METER_CANON', 'SUPPLY_CONNECTION',
    'WATER_SUBTOTAL', 'WATER_VAT', 'WATER_TOTAL',
    'WASTE_COLLECTION', 'WASTE_TOTAL', 'TOTAL_TO_PAY'));

CREATE TABLE water_invoice_detail (
    invoice_id BIGINT PRIMARY KEY,
    billing_period_label VARCHAR(128),
    meter_number VARCHAR(64),
    caliber VARCHAR(32),
    max_flow_m3h NUMERIC(12,3),
    meter_type VARCHAR(64),
    previous_reading NUMERIC(14,3),
    previous_reading_date DATE,
    current_reading NUMERIC(14,3),
    current_reading_date DATE,
    consumption_m3 NUMERIC(14,3),
    reading_type VARCHAR(64),
    billed_days INTEGER,
    tariff VARCHAR(128),
    category VARCHAR(128),
    main_activity VARCHAR(255),
    users INTEGER,
    average_daily_consumption_m3 NUMERIC(12,3),
    average_daily_amount NUMERIC(12,2),
    CONSTRAINT fk_water_invoice_detail_invoice FOREIGN KEY (invoice_id)
        REFERENCES invoice (id) ON DELETE CASCADE,
    CONSTRAINT ck_water_invoice_detail_billed_days
        CHECK (billed_days IS NULL OR billed_days >= 0),
    CONSTRAINT ck_water_invoice_detail_users
        CHECK (users IS NULL OR users >= 0)
);
