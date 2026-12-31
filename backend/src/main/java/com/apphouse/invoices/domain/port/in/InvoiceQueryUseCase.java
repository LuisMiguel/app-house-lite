package com.apphouse.invoices.domain.port.in;

import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceQuery;

/**
 * Caso de uso de consulta de facturas con autorización por módulo y alcance de grupo. Java puro.
 */
public interface InvoiceQueryUseCase {

    InvoicePage listInvoices(String actorEmail, InvoiceQuery query);

    InvoiceDetail getInvoice(String actorEmail, Long id);
}
