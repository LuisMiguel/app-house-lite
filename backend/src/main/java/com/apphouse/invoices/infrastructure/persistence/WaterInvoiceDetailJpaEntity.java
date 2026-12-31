package com.apphouse.invoices.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Entidad JPA de {@code water_invoice_detail} (uno a uno con la factura del agua). Solo existe en
 * infraestructura; el dominio usa
 * {@link com.apphouse.invoices.domain.model.WaterInvoiceDetail}.
 */
@Entity
@Table(name = "water_invoice_detail")
public class WaterInvoiceDetailJpaEntity {

    @Id
    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "billing_period_label", length = 128)
    private String billingPeriodLabel;

    @Column(name = "meter_number", length = 64)
    private String meterNumber;

    @Column(name = "caliber", length = 32)
    private String caliber;

    @Column(name = "max_flow_m3h", precision = 12, scale = 3)
    private BigDecimal maxFlowM3h;

    @Column(name = "meter_type", length = 64)
    private String meterType;

    @Column(name = "previous_reading", precision = 14, scale = 3)
    private BigDecimal previousReading;

    @Column(name = "previous_reading_date")
    private LocalDate previousReadingDate;

    @Column(name = "current_reading", precision = 14, scale = 3)
    private BigDecimal currentReading;

    @Column(name = "current_reading_date")
    private LocalDate currentReadingDate;

    @Column(name = "consumption_m3", precision = 14, scale = 3)
    private BigDecimal consumptionM3;

    @Column(name = "reading_type", length = 64)
    private String readingType;

    @Column(name = "billed_days")
    private Integer billedDays;

    @Column(name = "tariff", length = 128)
    private String tariff;

    @Column(name = "category", length = 128)
    private String category;

    @Column(name = "main_activity", length = 255)
    private String mainActivity;

    @Column(name = "users")
    private Integer users;

    @Column(name = "average_daily_consumption_m3", precision = 12, scale = 3)
    private BigDecimal averageDailyConsumptionM3;

    @Column(name = "average_daily_amount", precision = 12, scale = 2)
    private BigDecimal averageDailyAmount;

    protected WaterInvoiceDetailJpaEntity() {
        // Requerido por JPA
    }

    public WaterInvoiceDetailJpaEntity(
            Long invoiceId,
            String billingPeriodLabel,
            String meterNumber,
            String caliber,
            BigDecimal maxFlowM3h,
            String meterType,
            BigDecimal previousReading,
            LocalDate previousReadingDate,
            BigDecimal currentReading,
            LocalDate currentReadingDate,
            BigDecimal consumptionM3,
            String readingType,
            Integer billedDays,
            String tariff,
            String category,
            String mainActivity,
            Integer users,
            BigDecimal averageDailyConsumptionM3,
            BigDecimal averageDailyAmount) {
        this.invoiceId = invoiceId;
        this.billingPeriodLabel = billingPeriodLabel;
        this.meterNumber = meterNumber;
        this.caliber = caliber;
        this.maxFlowM3h = maxFlowM3h;
        this.meterType = meterType;
        this.previousReading = previousReading;
        this.previousReadingDate = previousReadingDate;
        this.currentReading = currentReading;
        this.currentReadingDate = currentReadingDate;
        this.consumptionM3 = consumptionM3;
        this.readingType = readingType;
        this.billedDays = billedDays;
        this.tariff = tariff;
        this.category = category;
        this.mainActivity = mainActivity;
        this.users = users;
        this.averageDailyConsumptionM3 = averageDailyConsumptionM3;
        this.averageDailyAmount = averageDailyAmount;
    }

    public Long getInvoiceId() {
        return invoiceId;
    }

    public String getBillingPeriodLabel() {
        return billingPeriodLabel;
    }

    public String getMeterNumber() {
        return meterNumber;
    }

    public String getCaliber() {
        return caliber;
    }

    public BigDecimal getMaxFlowM3h() {
        return maxFlowM3h;
    }

    public String getMeterType() {
        return meterType;
    }

    public BigDecimal getPreviousReading() {
        return previousReading;
    }

    public LocalDate getPreviousReadingDate() {
        return previousReadingDate;
    }

    public BigDecimal getCurrentReading() {
        return currentReading;
    }

    public LocalDate getCurrentReadingDate() {
        return currentReadingDate;
    }

    public BigDecimal getConsumptionM3() {
        return consumptionM3;
    }

    public String getReadingType() {
        return readingType;
    }

    public Integer getBilledDays() {
        return billedDays;
    }

    public String getTariff() {
        return tariff;
    }

    public String getCategory() {
        return category;
    }

    public String getMainActivity() {
        return mainActivity;
    }

    public Integer getUsers() {
        return users;
    }

    public BigDecimal getAverageDailyConsumptionM3() {
        return averageDailyConsumptionM3;
    }

    public BigDecimal getAverageDailyAmount() {
        return averageDailyAmount;
    }
}
