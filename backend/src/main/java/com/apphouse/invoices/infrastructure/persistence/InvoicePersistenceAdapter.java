package com.apphouse.invoices.infrastructure.persistence;

import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceQuery;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import java.time.Instant;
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
 * índice único lo provoca, devuelve la factura existente sin duplicar. La página se ordena por
 * {@code issue_date DESC, id DESC} y respeta el alcance de grupos.
 */
public class InvoicePersistenceAdapter implements InvoiceRepository {

    private static final String UNIQUE_CONSTRAINT = "ux_invoice_owner_supplier_number";

    private final InvoiceSpringDataRepository invoiceRepository;
    private final InvoiceLineSpringDataRepository lineRepository;
    private final InvoiceMapper mapper;
    private final TransactionTemplate transactionTemplate;

    public InvoicePersistenceAdapter(
            InvoiceSpringDataRepository invoiceRepository,
            InvoiceLineSpringDataRepository lineRepository,
            InvoiceMapper mapper,
            PlatformTransactionManager transactionManager) {
        this.invoiceRepository = invoiceRepository;
        this.lineRepository = lineRepository;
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
        return invoiceRepository.findById(id).map(entity -> new InvoiceDetail(
                mapper.toDomain(entity),
                lineRepository.findByInvoiceIdOrderBySortOrderAscIdAsc(id).stream()
                        .map(mapper::toDomain)
                        .toList()));
    }

    private Invoice insert(Invoice invoice, List<InvoiceLine> lines) {
        Invoice persistable = invoice.createdAt() != null
                ? invoice
                : invoice.withOrigin(
                        invoice.ownerGroupId(),
                        invoice.sourceMessageId(),
                        invoice.sourceAttachmentId(),
                        invoice.sourceFilterId(),
                        Instant.now());
        InvoiceJpaEntity savedHeader =
                invoiceRepository.saveAndFlush(mapper.toEntity(persistable));
        List<InvoiceLineJpaEntity> lineEntities = lines.stream()
                .map(line -> line.withInvoiceId(savedHeader.getId()))
                .map(mapper::toEntity)
                .toList();
        if (!lineEntities.isEmpty()) {
            lineRepository.saveAllAndFlush(lineEntities);
        }
        return mapper.toDomain(savedHeader);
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
