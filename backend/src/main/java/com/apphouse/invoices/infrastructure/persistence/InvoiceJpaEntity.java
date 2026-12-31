package com.apphouse.invoices.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Entidad JPA de {@code invoice}. Solo existe en infraestructura; el dominio usa
 * {@link com.apphouse.invoices.domain.model.Invoice}.
 */
@Entity
@Table(name = "invoice")
public class InvoiceJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_group_id", nullable = false)
    private Long ownerGroupId;

    @Column(name = "supplier_code", nullable = false, length = 32)
    private String supplierCode;

    @Column(name = "invoice_type", nullable = false, length = 32)
    private String invoiceType;

    @Column(name = "invoice_number", nullable = false, length = 64)
    private String invoiceNumber;

    @Column(name = "document_number", length = 64)
    private String documentNumber;

    @Column(name = "issuer_name", length = 255)
    private String issuerName;

    @Column(name = "issuer_tax_id", length = 32)
    private String issuerTaxId;

    @Column(name = "holder_name", length = 255)
    private String holderName;

    @Column(name = "supply_address", length = 500)
    private String supplyAddress;

    @Column(name = "contracted_plan", length = 255)
    private String contractedPlan;

    @Column(name = "contract_number", length = 64)
    private String contractNumber;

    @Column(name = "peak_power_kw", precision = 10, scale = 3)
    private BigDecimal peakPowerKw;

    @Column(name = "valley_power_kw", precision = 10, scale = 3)
    private BigDecimal valleyPowerKw;

    @Column(name = "billing_period_start")
    private LocalDate billingPeriodStart;

    @Column(name = "billing_period_end")
    private LocalDate billingPeriodEnd;

    @Column(name = "billed_days")
    private Integer billedDays;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "expected_payment_date")
    private LocalDate expectedPaymentDate;

    @Column(name = "energy_amount", precision = 12, scale = 2)
    private BigDecimal energyAmount;

    @Column(name = "energy_discount_amount", precision = 12, scale = 2)
    private BigDecimal energyDiscountAmount;

    @Column(name = "regulated_charges_amount", precision = 12, scale = 2)
    private BigDecimal regulatedChargesAmount;

    @Column(name = "services_other_amount", precision = 12, scale = 2)
    private BigDecimal servicesOtherAmount;

    @Column(name = "vat_amount", precision = 12, scale = 2)
    private BigDecimal vatAmount;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "payment_total_amount", precision = 12, scale = 2)
    private BigDecimal paymentTotalAmount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "source_message_id", nullable = false)
    private Long sourceMessageId;

    @Column(name = "source_attachment_id", nullable = false)
    private Long sourceAttachmentId;

    @Column(name = "source_filter_id", nullable = false)
    private Long sourceFilterId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InvoiceJpaEntity() {
        // Requerido por JPA
    }

    public InvoiceJpaEntity(
            Long id,
            Long ownerGroupId,
            String supplierCode,
            String invoiceType,
            String invoiceNumber,
            String documentNumber,
            String issuerName,
            String issuerTaxId,
            String holderName,
            String supplyAddress,
            String contractedPlan,
            String contractNumber,
            BigDecimal peakPowerKw,
            BigDecimal valleyPowerKw,
            LocalDate billingPeriodStart,
            LocalDate billingPeriodEnd,
            Integer billedDays,
            LocalDate issueDate,
            LocalDate expectedPaymentDate,
            BigDecimal energyAmount,
            BigDecimal energyDiscountAmount,
            BigDecimal regulatedChargesAmount,
            BigDecimal servicesOtherAmount,
            BigDecimal vatAmount,
            BigDecimal totalAmount,
            BigDecimal paymentTotalAmount,
            String currency,
            Long sourceMessageId,
            Long sourceAttachmentId,
            Long sourceFilterId,
            Instant createdAt) {
        this.id = id;
        this.ownerGroupId = ownerGroupId;
        this.supplierCode = supplierCode;
        this.invoiceType = invoiceType;
        this.invoiceNumber = invoiceNumber;
        this.documentNumber = documentNumber;
        this.issuerName = issuerName;
        this.issuerTaxId = issuerTaxId;
        this.holderName = holderName;
        this.supplyAddress = supplyAddress;
        this.contractedPlan = contractedPlan;
        this.contractNumber = contractNumber;
        this.peakPowerKw = peakPowerKw;
        this.valleyPowerKw = valleyPowerKw;
        this.billingPeriodStart = billingPeriodStart;
        this.billingPeriodEnd = billingPeriodEnd;
        this.billedDays = billedDays;
        this.issueDate = issueDate;
        this.expectedPaymentDate = expectedPaymentDate;
        this.energyAmount = energyAmount;
        this.energyDiscountAmount = energyDiscountAmount;
        this.regulatedChargesAmount = regulatedChargesAmount;
        this.servicesOtherAmount = servicesOtherAmount;
        this.vatAmount = vatAmount;
        this.totalAmount = totalAmount;
        this.paymentTotalAmount = paymentTotalAmount;
        this.currency = currency;
        this.sourceMessageId = sourceMessageId;
        this.sourceAttachmentId = sourceAttachmentId;
        this.sourceFilterId = sourceFilterId;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getOwnerGroupId() {
        return ownerGroupId;
    }

    public String getSupplierCode() {
        return supplierCode;
    }

    public String getInvoiceType() {
        return invoiceType;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public String getIssuerName() {
        return issuerName;
    }

    public String getIssuerTaxId() {
        return issuerTaxId;
    }

    public String getHolderName() {
        return holderName;
    }

    public String getSupplyAddress() {
        return supplyAddress;
    }

    public String getContractedPlan() {
        return contractedPlan;
    }

    public String getContractNumber() {
        return contractNumber;
    }

    public BigDecimal getPeakPowerKw() {
        return peakPowerKw;
    }

    public BigDecimal getValleyPowerKw() {
        return valleyPowerKw;
    }

    public LocalDate getBillingPeriodStart() {
        return billingPeriodStart;
    }

    public LocalDate getBillingPeriodEnd() {
        return billingPeriodEnd;
    }

    public Integer getBilledDays() {
        return billedDays;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getExpectedPaymentDate() {
        return expectedPaymentDate;
    }

    public BigDecimal getEnergyAmount() {
        return energyAmount;
    }

    public BigDecimal getEnergyDiscountAmount() {
        return energyDiscountAmount;
    }

    public BigDecimal getRegulatedChargesAmount() {
        return regulatedChargesAmount;
    }

    public BigDecimal getServicesOtherAmount() {
        return servicesOtherAmount;
    }

    public BigDecimal getVatAmount() {
        return vatAmount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public BigDecimal getPaymentTotalAmount() {
        return paymentTotalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public Long getSourceMessageId() {
        return sourceMessageId;
    }

    public Long getSourceAttachmentId() {
        return sourceAttachmentId;
    }

    public Long getSourceFilterId() {
        return sourceFilterId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
