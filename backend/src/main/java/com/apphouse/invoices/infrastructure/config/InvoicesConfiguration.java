package com.apphouse.invoices.infrastructure.config;

import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.invoices.application.service.AqualiaWaterBillProcessor;
import com.apphouse.invoices.application.service.IberdrolaElectricityBillProcessor;
import com.apphouse.invoices.application.service.InvoiceIngestionService;
import com.apphouse.invoices.application.service.InvoiceQueryService;
import com.apphouse.invoices.domain.port.in.InvoiceQueryUseCase;
import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import com.apphouse.invoices.domain.port.out.PdfDocumentReader;
import com.apphouse.invoices.domain.service.AqualiaBillParser;
import com.apphouse.invoices.domain.service.IberdrolaBillParser;
import com.apphouse.invoices.infrastructure.pdf.PdfBoxDocumentReader;
import com.apphouse.invoices.infrastructure.persistence.InvoiceLineSpringDataRepository;
import com.apphouse.invoices.infrastructure.persistence.InvoiceMapper;
import com.apphouse.invoices.infrastructure.persistence.InvoicePersistenceAdapter;
import com.apphouse.invoices.infrastructure.persistence.InvoiceSpringDataRepository;
import com.apphouse.invoices.infrastructure.persistence.WaterInvoiceDetailSpringDataRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import java.time.Clock;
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
    public IberdrolaBillParser iberdrolaBillParser() {
        return new IberdrolaBillParser();
    }

    @Bean
    public AqualiaBillParser aqualiaBillParser() {
        return new AqualiaBillParser();
    }

    @Bean
    public InvoiceRepository invoiceRepository(
            InvoiceSpringDataRepository invoiceSpringDataRepository,
            InvoiceLineSpringDataRepository invoiceLineSpringDataRepository,
            WaterInvoiceDetailSpringDataRepository waterInvoiceDetailSpringDataRepository,
            InvoiceMapper invoiceMapper,
            PlatformTransactionManager transactionManager) {
        return new InvoicePersistenceAdapter(
                invoiceSpringDataRepository,
                invoiceLineSpringDataRepository,
                waterInvoiceDetailSpringDataRepository,
                invoiceMapper,
                transactionManager);
    }

    @Bean
    public InvoiceIngestionService invoiceIngestionService(InvoiceRepository invoiceRepository) {
        return new InvoiceIngestionService(invoiceRepository, Clock.systemUTC());
    }

    @Bean
    public MailProcessor iberdrolaElectricityBillProcessor(
            PdfDocumentReader pdfDocumentReader,
            IberdrolaBillParser iberdrolaBillParser,
            InvoiceIngestionService invoiceIngestionService,
            MailMessageRepository mailMessageRepository) {
        return new IberdrolaElectricityBillProcessor(
                pdfDocumentReader,
                iberdrolaBillParser,
                invoiceIngestionService,
                mailMessageRepository);
    }

    @Bean
    public MailProcessor aqualiaWaterBillProcessor(
            PdfDocumentReader pdfDocumentReader,
            AqualiaBillParser aqualiaBillParser,
            InvoiceIngestionService invoiceIngestionService,
            MailMessageRepository mailMessageRepository) {
        return new AqualiaWaterBillProcessor(
                pdfDocumentReader,
                aqualiaBillParser,
                invoiceIngestionService,
                mailMessageRepository);
    }

    @Bean
    public InvoiceQueryUseCase invoiceQueryUseCase(
            InvoiceRepository invoiceRepository, AuthorizationUseCase authorizationUseCase) {
        return new InvoiceQueryService(invoiceRepository, authorizationUseCase);
    }
}
