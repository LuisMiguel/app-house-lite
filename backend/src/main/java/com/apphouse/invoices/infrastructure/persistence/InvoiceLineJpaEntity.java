package com.apphouse.invoices.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Entidad JPA de {@code invoice_line}. Solo existe en infraestructura; el dominio usa
 * {@link com.apphouse.invoices.domain.model.InvoiceLine}.
 */
@Entity
@Table(name = "invoice_line")
public class InvoiceLineJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_id", nullable = false)
    private Long invoiceId;

    @Column(name = "line_type", nullable = false, length = 32)
    private String lineType;

    @Column(name = "concept", nullable = false, length = 255)
    private String concept;

    @Column(name = "limit_quantity", precision = 12, scale = 3)
    private BigDecimal limitQuantity;

    @Column(name = "quantity", precision = 12, scale = 3)
    private BigDecimal quantity;

    @Column(name = "unit", length = 32)
    private String unit;

    @Column(name = "unit_price", precision = 12, scale = 6)
    private BigDecimal unitPrice;

    @Column(name = "discount_percent", precision = 6, scale = 3)
    private BigDecimal discountPercent;

    @Column(name = "tax_base_amount", precision = 12, scale = 2)
    private BigDecimal taxBaseAmount;

    @Column(name = "vat_rate", precision = 6, scale = 3)
    private BigDecimal vatRate;

    @Column(name = "vat_amount", precision = 12, scale = 2)
    private BigDecimal vatAmount;

    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "total_amount", precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "period_end_date")
    private LocalDate periodEndDate;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected InvoiceLineJpaEntity() {
        // Requerido por JPA
    }

    public InvoiceLineJpaEntity(
            Long id,
            Long invoiceId,
            String lineType,
            String concept,
            BigDecimal limitQuantity,
            BigDecimal quantity,
            String unit,
            BigDecimal unitPrice,
            BigDecimal discountPercent,
            BigDecimal taxBaseAmount,
            BigDecimal vatRate,
            BigDecimal vatAmount,
            BigDecimal amount,
            BigDecimal totalAmount,
            LocalDate periodEndDate,
            int sortOrder) {
        this.id = id;
        this.invoiceId = invoiceId;
        this.lineType = lineType;
        this.concept = concept;
        this.limitQuantity = limitQuantity;
        this.quantity = quantity;
        this.unit = unit;
        this.unitPrice = unitPrice;
        this.discountPercent = discountPercent;
        this.taxBaseAmount = taxBaseAmount;
        this.vatRate = vatRate;
        this.vatAmount = vatAmount;
        this.amount = amount;
        this.totalAmount = totalAmount;
        this.periodEndDate = periodEndDate;
        this.sortOrder = sortOrder;
    }

    public Long getId() {
        return id;
    }

    public Long getInvoiceId() {
        return invoiceId;
    }

    public String getLineType() {
        return lineType;
    }

    public String getConcept() {
        return concept;
    }

    public BigDecimal getLimitQuantity() {
        return limitQuantity;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public String getUnit() {
        return unit;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent;
    }

    public BigDecimal getTaxBaseAmount() {
        return taxBaseAmount;
    }

    public BigDecimal getVatRate() {
        return vatRate;
    }

    public BigDecimal getVatAmount() {
        return vatAmount;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public LocalDate getPeriodEndDate() {
        return periodEndDate;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
