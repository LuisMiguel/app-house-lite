package com.apphouse.invoices.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class InvoiceIngestionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final InvoiceRepository repository = mock(InvoiceRepository.class);
    private final InvoiceIngestionService service = new InvoiceIngestionService(repository, CLOCK);

    @Test
    void insertsParsedInvoiceWithOriginAndClockWhenUniqueKeyIsNew() {
        Invoice parsed = parsedInvoice("INV-1");
        List<InvoiceLine> lines = List.of(line("65.07"));
        Invoice saved = parsed
                .withOrigin(9L, 50L, 900L, 7L, NOW)
                .withId(123L);
        given(repository.existsByUniqueKey(9L, InvoiceSupplier.IBERDROLA, "INV-1"))
                .willReturn(false);
        given(repository.save(any(), anyList())).willReturn(saved);

        Invoice result = service.ingest(parsed, lines, 9L, 50L, 900L, 7L);

        assertThat(result).isSameAs(saved);
        verify(repository).save(
                org.mockito.ArgumentMatchers.argThat(invoice ->
                        invoice.id() == null
                                && Long.valueOf(9L).equals(invoice.ownerGroupId())
                                && Long.valueOf(50L).equals(invoice.sourceMessageId())
                                && Long.valueOf(900L).equals(invoice.sourceAttachmentId())
                                && Long.valueOf(7L).equals(invoice.sourceFilterId())
                                && NOW.equals(invoice.createdAt())),
                org.mockito.ArgumentMatchers.eq(lines));
    }

    @Test
    void returnsExistingWithoutInsertingWhenUniqueKeyAlreadyExists() {
        Invoice parsed = parsedInvoice("INV-1");
        given(repository.existsByUniqueKey(9L, InvoiceSupplier.IBERDROLA, "INV-1"))
                .willReturn(true);

        Invoice result = service.ingest(parsed, List.of(line("65.07")), 9L, 50L, 900L, 7L);

        verify(repository, never()).save(any(), anyList());
        assertThat(result.id()).isNull();
        assertThat(result.ownerGroupId()).isEqualTo(9L);
        assertThat(result.sourceMessageId()).isEqualTo(50L);
        assertThat(result.sourceAttachmentId()).isEqualTo(900L);
        assertThat(result.sourceFilterId()).isEqualTo(7L);
        assertThat(result.createdAt()).isEqualTo(NOW);
    }

    @Test
    void acceptsNullLinesAsEmptyList() {
        Invoice parsed = parsedInvoice("INV-1");
        given(repository.existsByUniqueKey(9L, InvoiceSupplier.IBERDROLA, "INV-1"))
                .willReturn(false);
        given(repository.save(any(), anyList())).willReturn(parsed);

        service.ingest(parsed, null, 9L, 50L, 900L, 7L);

        verify(repository).save(any(), org.mockito.ArgumentMatchers.eq(List.of()));
    }

    @Test
    void rejectsMissingRequiredArguments() {
        Invoice parsed = parsedInvoice("INV-1");
        List<InvoiceLine> lines = List.of(line("65.07"));
        assertThatThrownBy(() -> service.ingest(null, lines, 9L, 50L, 900L, 7L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.ingest(parsed, lines, null, 50L, 900L, 7L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.ingest(parsed, lines, 9L, null, 900L, 7L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.ingest(parsed, lines, 9L, 50L, null, 7L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.ingest(parsed, lines, 9L, 50L, 900L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceIngestionService(null, CLOCK))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new InvoiceIngestionService(repository, null))
                .isInstanceOf(NullPointerException.class);
    }

    private static Invoice parsedInvoice(String number) {
        return new Invoice(
                null,
                null,
                InvoiceSupplier.IBERDROLA,
                InvoiceType.ELECTRICITY,
                number,
                "TITULAR",
                "DIRECCION",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                LocalDate.of(2026, 11, 25),
                null,
                null,
                null,
                null,
                null,
                null,
                new BigDecimal("65.07"),
                "EUR",
                null,
                null,
                null,
                null);
    }

    private static InvoiceLine line(String amount) {
        return new InvoiceLine(
                null,
                null,
                InvoiceLineType.INVOICE_TOTAL,
                "TOTAL IMPORTE FACTURA",
                null,
                null,
                null,
                null,
                new BigDecimal(amount),
                null,
                0);
    }
}
