package com.apphouse.invoices.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.invoices.application.service.IberdrolaElectricityBillProcessor;
import com.apphouse.invoices.application.service.InvoiceIngestionService;
import com.apphouse.invoices.application.service.InvoiceQueryService;
import com.apphouse.invoices.domain.port.in.InvoiceQueryUseCase;
import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import com.apphouse.invoices.domain.port.out.PdfDocumentReader;
import com.apphouse.invoices.domain.service.IberdrolaBillParser;
import com.apphouse.invoices.infrastructure.pdf.PdfBoxDocumentReader;
import com.apphouse.invoices.infrastructure.persistence.InvoiceLineSpringDataRepository;
import com.apphouse.invoices.infrastructure.persistence.InvoiceMapper;
import com.apphouse.invoices.infrastructure.persistence.InvoicePersistenceAdapter;
import com.apphouse.invoices.infrastructure.persistence.InvoiceSpringDataRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

class InvoicesConfigurationTest {

    private final InvoicesConfiguration configuration = new InvoicesConfiguration();

    @Test
    void wiresInvoicesBeansAndProcessorWithStableCode() {
        InvoiceMapper mapper = configuration.invoiceMapper();
        assertThat(mapper).isNotNull();

        PdfDocumentReader pdfDocumentReader = configuration.pdfDocumentReader();
        assertThat(pdfDocumentReader).isInstanceOf(PdfBoxDocumentReader.class);

        IberdrolaBillParser parser = configuration.iberdrolaBillParser();
        assertThat(parser).isNotNull();

        InvoiceRepository repository = configuration.invoiceRepository(
                mock(InvoiceSpringDataRepository.class),
                mock(InvoiceLineSpringDataRepository.class),
                mapper,
                mock(PlatformTransactionManager.class));
        assertThat(repository).isInstanceOf(InvoicePersistenceAdapter.class);

        InvoiceIngestionService ingestionService =
                configuration.invoiceIngestionService(repository);
        assertThat(ingestionService).isNotNull();

        MailProcessor processor = configuration.iberdrolaElectricityBillProcessor(
                pdfDocumentReader,
                parser,
                ingestionService,
                mock(MailMessageRepository.class));
        assertThat(processor).isInstanceOf(IberdrolaElectricityBillProcessor.class);
        assertThat(processor.getCode())
                .isEqualTo(IberdrolaElectricityBillProcessor.CODE)
                .isEqualTo("IBERDROLA_ELECTRICITY_BILL");
        assertThat(List.of(processor)).extracting(MailProcessor::getCode)
                .containsExactly("IBERDROLA_ELECTRICITY_BILL");

        InvoiceQueryUseCase queryUseCase = configuration.invoiceQueryUseCase(
                repository, mock(AuthorizationUseCase.class));
        assertThat(queryUseCase).isInstanceOf(InvoiceQueryService.class);
    }
}
