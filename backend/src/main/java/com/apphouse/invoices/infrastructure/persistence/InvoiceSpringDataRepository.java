package com.apphouse.invoices.infrastructure.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Repositorio Spring Data de facturas.
 */
public interface InvoiceSpringDataRepository
        extends JpaRepository<InvoiceJpaEntity, Long>,
                JpaSpecificationExecutor<InvoiceJpaEntity> {

    Optional<InvoiceJpaEntity> findByOwnerGroupIdAndSupplierCodeAndInvoiceNumber(
            Long ownerGroupId, String supplierCode, String invoiceNumber);

    boolean existsByOwnerGroupIdAndSupplierCodeAndInvoiceNumber(
            Long ownerGroupId, String supplierCode, String invoiceNumber);
}
