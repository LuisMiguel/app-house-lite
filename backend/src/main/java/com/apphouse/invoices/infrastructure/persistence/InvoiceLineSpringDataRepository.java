package com.apphouse.invoices.infrastructure.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositorio Spring Data de líneas de factura.
 */
public interface InvoiceLineSpringDataRepository extends JpaRepository<InvoiceLineJpaEntity, Long> {

    List<InvoiceLineJpaEntity> findByInvoiceIdOrderBySortOrderAscIdAsc(Long invoiceId);
}
