package com.apphouse.invoices.application.service;

import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDocument;
import com.apphouse.invoices.domain.model.InvoiceDraft;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Alta idempotente de facturas extraídas de un correo. Completa el origen de la factura y, si la
 * clave única {@code (ownerGroupId, supplier, invoiceNumber)} ya existe, devuelve éxito sin
 * insertar. Las carreras contra el índice único las resuelve el adaptador de persistencia. Java
 * puro.
 */
public class InvoiceIngestionService {

    private final InvoiceRepository invoiceRepository;
    private final Clock clock;

    public InvoiceIngestionService(InvoiceRepository invoiceRepository, Clock clock) {
        this.invoiceRepository =
                Objects.requireNonNull(invoiceRepository, "Invoice repository is required");
        this.clock = Objects.requireNonNull(clock, "Clock is required");
    }

    public Invoice ingest(
            Invoice parsedInvoice,
            List<InvoiceLine> lines,
            Long ownerGroupId,
            Long sourceMessageId,
            Long sourceAttachmentId,
            Long sourceFilterId) {
        if (parsedInvoice == null) {
            throw new IllegalArgumentException("Parsed invoice is required");
        }
        validateOrigin(ownerGroupId, sourceMessageId, sourceAttachmentId, sourceFilterId);
        List<InvoiceLine> safeLines = lines == null ? List.of() : List.copyOf(lines);
        Invoice invoice = parsedInvoice.withOrigin(
                ownerGroupId,
                sourceMessageId,
                sourceAttachmentId,
                sourceFilterId,
                clock.instant());
        if (invoiceRepository.existsByUniqueKey(
                ownerGroupId, invoice.supplier(), invoice.invoiceNumber())) {
            return invoice;
        }
        return invoiceRepository.save(invoice, safeLines);
    }

    /**
     * Alta idempotente de un documento con una o varias facturas. Completa origen y
     * {@code createdAt} en cada factura y delega en el repositorio para persistir facturas, líneas
     * y detalle de agua en una única transacción.
     */
    public InvoiceDocument ingestDocument(
            InvoiceDocument parsedDocument,
            Long ownerGroupId,
            Long sourceMessageId,
            Long sourceAttachmentId,
            Long sourceFilterId) {
        if (parsedDocument == null) {
            throw new IllegalArgumentException("Parsed invoice document is required");
        }
        validateOrigin(ownerGroupId, sourceMessageId, sourceAttachmentId, sourceFilterId);
        Instant now = clock.instant();
        List<InvoiceDraft> drafts = parsedDocument.invoices().stream()
                .map(draft -> new InvoiceDraft(
                        draft.invoice().withOrigin(
                                ownerGroupId,
                                sourceMessageId,
                                sourceAttachmentId,
                                sourceFilterId,
                                now),
                        draft.lines(),
                        draft.waterDetail()))
                .toList();
        return invoiceRepository.saveDocument(new InvoiceDocument(drafts));
    }

    private static void validateOrigin(
            Long ownerGroupId,
            Long sourceMessageId,
            Long sourceAttachmentId,
            Long sourceFilterId) {
        if (ownerGroupId == null) {
            throw new IllegalArgumentException("Invoice ownerGroupId is required");
        }
        if (sourceMessageId == null) {
            throw new IllegalArgumentException("Invoice sourceMessageId is required");
        }
        if (sourceAttachmentId == null) {
            throw new IllegalArgumentException("Invoice sourceAttachmentId is required");
        }
        if (sourceFilterId == null) {
            throw new IllegalArgumentException("Invoice sourceFilterId is required");
        }
    }
}
