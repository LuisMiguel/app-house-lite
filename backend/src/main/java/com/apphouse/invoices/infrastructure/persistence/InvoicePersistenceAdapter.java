package com.apphouse.invoices.infrastructure.persistence;

import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoiceDocument;
import com.apphouse.invoices.domain.model.InvoiceDraft;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceQuery;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.WaterInvoiceDetail;
import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Adaptador JPA del puerto {@link InvoiceRepository}. El alta es idempotente por la clave única
 * {@code (owner_group_id, supplier_code, invoice_number)}: si ya existe, o una carrera contra el
 * índice único lo provoca, devuelve la factura existente sin duplicar. El alta de un documento
 * persiste todas sus facturas, líneas y detalle de agua en una única transacción. La página se
 * ordena por {@code issue_date DESC, id DESC} y respeta el alcance de grupos.
 */
public class InvoicePersistenceAdapter implements InvoiceRepository {

    private static final String UNIQUE_CONSTRAINT = "ux_invoice_owner_supplier_number";

    private final InvoiceSpringDataRepository invoiceRepository;
    private final InvoiceLineSpringDataRepository lineRepository;
    private final WaterInvoiceDetailSpringDataRepository waterDetailRepository;
    private final InvoiceMapper mapper;
    private final TransactionTemplate transactionTemplate;

    public InvoicePersistenceAdapter(
            InvoiceSpringDataRepository invoiceRepository,
            InvoiceLineSpringDataRepository lineRepository,
            WaterInvoiceDetailSpringDataRepository waterDetailRepository,
            InvoiceMapper mapper,
            PlatformTransactionManager transactionManager) {
        this.invoiceRepository = invoiceRepository;
        this.lineRepository = lineRepository;
        this.waterDetailRepository = waterDetailRepository;
        this.mapper = mapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public boolean existsByUniqueKey(
            Long ownerGroupId, InvoiceSupplier supplier, String invoiceNumber) {
        if (supplier == null || invoiceNumber == null) {
            return false;
        }
        return invoiceRepository.existsByOwnerGroupIdAndSupplierCodeAndInvoiceNumber(
                ownerGroupId, supplier.code(), invoiceNumber);
    }

    @Override
    public Invoice save(Invoice invoice, List<InvoiceLine> lines) {
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice is required");
        }
        Long ownerGroupId = invoice.ownerGroupId();
        Optional<Invoice> existing = findByUniqueKey(
                ownerGroupId, invoice.supplier().code(), invoice.invoiceNumber());
        if (existing.isPresent()) {
            return existing.get();
        }
        List<InvoiceLine> safeLines = lines == null ? List.of() : List.copyOf(lines);
        try {
            Invoice saved = transactionTemplate.execute(status -> insert(invoice, safeLines));
            if (saved == null) {
                throw new IllegalStateException("Invoice transaction returned no result");
            }
            return saved;
        } catch (DataIntegrityViolationException ex) {
            if (isUniqueKeyViolation(ex)) {
                return findByUniqueKey(ownerGroupId, invoice.supplier().code(),
                        invoice.invoiceNumber())
                        .orElseThrow(() -> ex);
            }
            throw ex;
        }
    }

    @Override
    public InvoiceDocument saveDocument(InvoiceDocument document) {
        if (document == null) {
            throw new IllegalArgumentException("Invoice document is required");
        }
        try {
            return executeDocumentTransaction(document);
        } catch (DataIntegrityViolationException ex) {
            if (!isUniqueKeyViolation(ex)) {
                throw ex;
            }
            try {
                return executeDocumentTransaction(document);
            } catch (DataIntegrityViolationException retryEx) {
                if (!isUniqueKeyViolation(retryEx)) {
                    throw retryEx;
                }
                return resolveExistingDocument(document, retryEx);
            }
        }
    }

    @Override
    public InvoicePage findPage(Set<Long> visibleGroupIds, InvoiceQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Invoice query is required");
        }
        PageRequest pageRequest = PageRequest.of(
                query.page(),
                query.size(),
                Sort.by(Sort.Order.desc("issueDate"), Sort.Order.desc("id")));
        Page<InvoiceJpaEntity> page = invoiceRepository.findAll(
                InvoiceSpecifications.filtered(visibleGroupIds, query), pageRequest);
        List<Invoice> content = page.getContent().stream().map(mapper::toDomain).toList();
        return new InvoicePage(
                content, query.page(), query.size(), page.getTotalElements(),
                page.getTotalPages());
    }

    @Override
    public Optional<InvoiceDetail> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return invoiceRepository.findById(id).map(entity -> {
            Invoice invoice = mapper.toDomain(entity);
            List<InvoiceLine> lines = lineRepository.findByInvoiceIdOrderBySortOrderAscIdAsc(id)
                    .stream()
                    .map(mapper::toDomain)
                    .toList();
            WaterInvoiceDetail waterDetail = waterDetailRepository.findById(id)
                    .map(mapper::toDomain)
                    .orElse(null);
            return new InvoiceDetail(invoice, lines, waterDetail);
        });
    }

    private InvoiceDocument executeDocumentTransaction(InvoiceDocument document) {
        InvoiceDocument saved = transactionTemplate.execute(status -> persistDocument(document));
        if (saved == null) {
            throw new IllegalStateException("Invoice document transaction returned no result");
        }
        return saved;
    }

    private InvoiceDocument persistDocument(InvoiceDocument document) {
        List<InvoiceDraft> drafts = new ArrayList<>();
        for (InvoiceDraft draft : document.invoices()) {
            Invoice invoice = withCreatedAtIfNull(draft.invoice());
            Optional<InvoiceJpaEntity> existing = invoiceRepository
                    .findByOwnerGroupIdAndSupplierCodeAndInvoiceNumber(
                            invoice.ownerGroupId(),
                            invoice.supplier().code(),
                            invoice.invoiceNumber());
            if (existing.isPresent()) {
                Invoice existingInvoice = mapper.toDomain(existing.get());
                ensureWaterDetail(draft.waterDetail(), existingInvoice.id());
                drafts.add(new InvoiceDraft(
                        existingInvoice,
                        linesWithInvoiceId(draft.lines(), existingInvoice.id()),
                        draft.waterDetail()));
            } else {
                drafts.add(insertDraft(invoice, draft));
            }
        }
        return new InvoiceDocument(drafts);
    }

    private InvoiceDraft insertDraft(Invoice invoice, InvoiceDraft draft) {
        InvoiceJpaEntity savedHeader =
                invoiceRepository.saveAndFlush(mapper.toEntity(invoice));
        Long invoiceId = savedHeader.getId();
        List<InvoiceLine> lines = linesWithInvoiceId(draft.lines(), invoiceId);
        List<InvoiceLineJpaEntity> lineEntities = lines.stream()
                .map(mapper::toEntity)
                .toList();
        if (!lineEntities.isEmpty()) {
            lineRepository.saveAllAndFlush(lineEntities);
        }
        if (draft.waterDetail() != null) {
            waterDetailRepository.saveAndFlush(mapper.toEntity(draft.waterDetail(), invoiceId));
        }
        return new InvoiceDraft(mapper.toDomain(savedHeader), lines, draft.waterDetail());
    }

    private void ensureWaterDetail(WaterInvoiceDetail waterDetail, Long invoiceId) {
        if (waterDetail != null && !waterDetailRepository.existsById(invoiceId)) {
            waterDetailRepository.saveAndFlush(mapper.toEntity(waterDetail, invoiceId));
        }
    }

    private InvoiceDocument resolveExistingDocument(InvoiceDocument document, RuntimeException cause) {
        List<InvoiceDraft> drafts = new ArrayList<>();
        for (InvoiceDraft draft : document.invoices()) {
            Invoice invoice = draft.invoice();
            InvoiceJpaEntity existing = invoiceRepository
                    .findByOwnerGroupIdAndSupplierCodeAndInvoiceNumber(
                            invoice.ownerGroupId(),
                            invoice.supplier().code(),
                            invoice.invoiceNumber())
                    .orElseThrow(() -> cause);
            drafts.add(new InvoiceDraft(
                    mapper.toDomain(existing), draft.lines(), draft.waterDetail()));
        }
        return new InvoiceDocument(drafts);
    }

    private Invoice insert(Invoice invoice, List<InvoiceLine> lines) {
        InvoiceJpaEntity savedHeader =
                invoiceRepository.saveAndFlush(mapper.toEntity(withCreatedAtIfNull(invoice)));
        List<InvoiceLineJpaEntity> lineEntities = lines.stream()
                .map(line -> line.withInvoiceId(savedHeader.getId()))
                .map(mapper::toEntity)
                .toList();
        if (!lineEntities.isEmpty()) {
            lineRepository.saveAllAndFlush(lineEntities);
        }
        return mapper.toDomain(savedHeader);
    }

    private static List<InvoiceLine> linesWithInvoiceId(List<InvoiceLine> lines, Long invoiceId) {
        return lines.stream().map(line -> line.withInvoiceId(invoiceId)).toList();
    }

    private static Invoice withCreatedAtIfNull(Invoice invoice) {
        if (invoice.createdAt() != null) {
            return invoice;
        }
        return invoice.withOrigin(
                invoice.ownerGroupId(),
                invoice.sourceMessageId(),
                invoice.sourceAttachmentId(),
                invoice.sourceFilterId(),
                Instant.now());
    }

    private Optional<Invoice> findByUniqueKey(
            Long ownerGroupId, String supplierCode, String invoiceNumber) {
        return invoiceRepository.findByOwnerGroupIdAndSupplierCodeAndInvoiceNumber(
                ownerGroupId, supplierCode, invoiceNumber).map(mapper::toDomain);
    }

    private static boolean isUniqueKeyViolation(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains(UNIQUE_CONSTRAINT)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
