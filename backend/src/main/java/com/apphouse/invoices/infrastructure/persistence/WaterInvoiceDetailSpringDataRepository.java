package com.apphouse.invoices.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositorio Spring Data del detalle de las facturas del agua.
 */
public interface WaterInvoiceDetailSpringDataRepository
        extends JpaRepository<WaterInvoiceDetailJpaEntity, Long> {
}
