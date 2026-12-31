package com.apphouse.invoices.application.service;

import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoiceNotFoundException;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceQuery;
import com.apphouse.invoices.domain.port.in.InvoiceQueryUseCase;
import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import com.apphouse.modules.domain.model.DeclaredModule;
import java.util.Objects;

/**
 * Caso de uso de consulta de facturas. Java puro: aplica la autorización del módulo
 * {@code invoices} (rol READER o ADMIN) y el alcance de grupo del actor; los detalles fuera de
 * alcance o inexistentes se comportan como no encontrados.
 */
public class InvoiceQueryService implements InvoiceQueryUseCase {

    private final InvoiceRepository invoiceRepository;
    private final AuthorizationUseCase authorization;

    public InvoiceQueryService(
            InvoiceRepository invoiceRepository, AuthorizationUseCase authorization) {
        this.invoiceRepository =
                Objects.requireNonNull(invoiceRepository, "Invoice repository is required");
        this.authorization =
                Objects.requireNonNull(authorization, "Authorization use case is required");
    }

    @Override
    public InvoicePage listInvoices(String actorEmail, InvoiceQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Invoice query is required");
        }
        AuthorizationContext context = authorization.authorizeModule(
                actorEmail, DeclaredModule.INVOICES.code());
        authorization.requireScopeAvailable(context);
        return invoiceRepository.findPage(context.scope().visibleGroupIds(), query);
    }

    @Override
    public InvoiceDetail getInvoice(String actorEmail, Long id) {
        AuthorizationContext context = authorization.authorizeModule(
                actorEmail, DeclaredModule.INVOICES.code());
        authorization.requireScopeAvailable(context);
        InvoiceDetail detail = invoiceRepository.findById(id)
                .orElseThrow(() -> new InvoiceNotFoundException(
                        "Invoice not found: " + id));
        authorization.requireElementInScope(context, detail.invoice().ownerGroupId());
        return detail;
    }
}
