package com.apphouse.invoices.infrastructure.config;

import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import com.apphouse.invoices.domain.port.out.PdfDocumentReader;
import com.apphouse.invoices.infrastructure.pdf.PdfBoxDocumentReader;
import com.apphouse.invoices.infrastructure.persistence.InvoiceLineSpringDataRepository;
import com.apphouse.invoices.infrastructure.persistence.InvoiceMapper;
import com.apphouse.invoices.infrastructure.persistence.InvoicePersistenceAdapter;
import com.apphouse.invoices.infrastructure.persistence.InvoiceSpringDataRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Wiring de beans del módulo {@code invoices} (constructor injection, sin anotaciones en dominio).
 */
@Configuration
public class InvoicesConfiguration {

    @Bean
    public InvoiceMapper invoiceMapper() {
        return new InvoiceMapper();
    }

    @Bean
    public PdfDocumentReader pdfDocumentReader() {
        return new PdfBoxDocumentReader();
    }

    @Bean
    public InvoiceRepository invoiceRepository(
            InvoiceSpringDataRepository invoiceSpringDataRepository,
            InvoiceLineSpringDataRepository invoiceLineSpringDataRepository,
            InvoiceMapper invoiceMapper,
            PlatformTransactionManager transactionManager) {
        return new InvoicePersistenceAdapter(
                invoiceSpringDataRepository,
                invoiceLineSpringDataRepository,
                invoiceMapper,
                transactionManager);
    }
}
