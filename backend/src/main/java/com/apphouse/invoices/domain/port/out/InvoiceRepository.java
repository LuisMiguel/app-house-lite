package com.apphouse.invoices.domain.port.out;

import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoiceDocument;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceQuery;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Puerto de persistencia y consulta de facturas. Java puro.
 */
public interface InvoiceRepository {

    boolean existsByUniqueKey(Long ownerGroupId, InvoiceSupplier supplier, String invoiceNumber);

    /**
     * Guarda cabecera y líneas de forma idempotente por la clave única
     * {@code (ownerGroupId, supplier, invoiceNumber)}. Si la factura ya existe, o una carrera
     * contra el índice único lo provoca, devuelve la factura existente sin duplicar ni lanzar
     * error.
     */
    Invoice save(Invoice invoice, List<InvoiceLine> lines);

    /**
     * Guarda en una única transacción todas las facturas de un documento con sus líneas y su
     * detalle de agua, de forma idempotente por la clave única de cada factura. Si una factura ya
     * existe no se duplica; si falta solo una fila se inserta; una carrera contra el índice único
     * se resuelve devolviendo las filas existentes.
     */
    InvoiceDocument saveDocument(InvoiceDocument document);

    InvoicePage findPage(Set<Long> visibleGroupIds, InvoiceQuery query);

    Optional<InvoiceDetail> findById(Long id);
}
