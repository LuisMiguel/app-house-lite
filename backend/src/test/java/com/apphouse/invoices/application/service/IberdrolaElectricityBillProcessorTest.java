package com.apphouse.invoices.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.notNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.invoices.domain.model.IberdrolaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.IberdrolaInvoiceParseResult;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.model.PdfReadResult;
import com.apphouse.invoices.domain.model.PdfTextLine;
import com.apphouse.invoices.domain.port.out.PdfDocumentReader;
import com.apphouse.invoices.domain.service.IberdrolaBillParser;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import com.apphouse.mailfilters.domain.processor.ProcessorPassword;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class IberdrolaElectricityBillProcessorTest {

    private static final Long MESSAGE_ID = 50L;
    private static final Long FILTER_ID = 7L;
    private static final Long OWNER_GROUP_ID = 99L;
    private static final Long ATTACHMENT_ID = 900L;
    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private static final String SECRET = "centinela-contrasena-pdf-123";
    private static final String INVOICE_NUMBER = "21261125010038540";

    private final PdfDocumentReader reader = mock(PdfDocumentReader.class);
    private final IberdrolaBillParser parser = mock(IberdrolaBillParser.class);
    private final InvoiceIngestionService ingestion = mock(InvoiceIngestionService.class);
    private final MailMessageRepository messageRepository = mock(MailMessageRepository.class);
    private final IberdrolaElectricityBillProcessor processor =
            new IberdrolaElectricityBillProcessor(reader, parser, ingestion, messageRepository);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void defaultAttachmentRecords() {
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(
                List.of(record(ATTACHMENT_ID, "factura.pdf", "application/pdf")));
    }

    @AfterEach
    void detachAppender() {
        Logger logger = (Logger) LoggerFactory.getLogger(IberdrolaElectricityBillProcessor.class);
        logger.detachAppender(appender);
    }

    @Test
    void hasStableProcessorCode() {
        assertThat(processor.getCode()).isEqualTo("IBERDROLA_ELECTRICITY_BILL");
    }

    @Test
    void returnsNoPdfAttachmentWhenThereAreNoPdfAttachments() {
        ProcessingResult empty = processor.process(context(List.of(), ProcessorPassword.absent()));
        ProcessingResult onlyText = processor.process(context(
                List.of(attachment("notas.txt", "text/plain")), ProcessorPassword.absent()));

        assertThat(empty.isSuccess()).isFalse();
        assertThat(empty.reason()).isEqualTo(IberdrolaInvoiceFailureReasons.NO_PDF_ATTACHMENT);
        assertThat(onlyText.reason()).isEqualTo(IberdrolaInvoiceFailureReasons.NO_PDF_ATTACHMENT);
        verifyNoInteractions(reader, parser, ingestion, messageRepository);
    }

    @Test
    void processesPdfAttachmentAndIngestsWithResolvedSourceIds() {
        byte[] content = {1, 2, 3};
        MailAttachment attachment = attachment("factura.pdf", "application/pdf", content);
        PdfReadResult read = PdfReadResult.ready(lines("linea"));
        stubRead(content, read);
        stubParse(read, parsedInvoice(INVOICE_NUMBER), parsedLines(), null);
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(
                List.of(record(ATTACHMENT_ID, "factura.pdf", "application/pdf")));

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.absent()));

        assertThat(result.isSuccess()).isTrue();
        verify(ingestion).ingest(
                eq(parsedInvoice(INVOICE_NUMBER)),
                eq(parsedLines()),
                eq(OWNER_GROUP_ID),
                eq(MESSAGE_ID),
                eq(ATTACHMENT_ID),
                eq(FILTER_ID));
    }

    @Test
    void selectsPdfByExtensionOrMimeAndResolvesRecordsWhenListsDiffer() {
        byte[] upper = {9};
        MailAttachment byExtension =
                attachment("FACTURA.PDF", "application/octet-stream", upper);
        PdfReadResult read = PdfReadResult.ready(lines("linea"));
        stubRead(upper, read);
        stubParse(read, parsedInvoice(INVOICE_NUMBER), parsedLines(), null);
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(List.of(
                record(1000L, "otro.txt", "text/plain"),
                record(ATTACHMENT_ID, "factura.pdf", "application/pdf")));

        ProcessingResult result = processor.process(context(
                List.of(attachment("notas.txt", "text/plain"), byExtension),
                ProcessorPassword.absent()));

        assertThat(result.isSuccess()).isTrue();
        verify(ingestion).ingest(
                any(), anyList(), eq(OWNER_GROUP_ID), eq(MESSAGE_ID), eq(ATTACHMENT_ID),
                eq(FILTER_ID));
    }

    @Test
    void reportsPasswordRequiredWhenContextHasNoPassword() {
        byte[] encrypted = {4, 5};
        MailAttachment attachment = attachment("cifrada.pdf", "application/pdf", encrypted);
        stubRead(encrypted, PdfReadResult.passwordRequired());

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.absent()));

        assertThat(result.reason()).isEqualTo(IberdrolaInvoiceFailureReasons.PDF_PASSWORD_REQUIRED);
        verify(reader).read(encrypted, null);
        verify(reader, never()).read(eq(encrypted), notNull());
        verifyNoInteractions(parser, ingestion);
    }

    @Test
    void reportsProcessorPasswordUnavailableWhenContextPasswordFailed() {
        byte[] encrypted = {4, 5};
        MailAttachment attachment = attachment("cifrada.pdf", "application/pdf", encrypted);
        stubRead(encrypted, PdfReadResult.passwordRequired());

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.unavailable()));

        assertThat(result.reason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.PROCESSOR_PASSWORD_UNAVAILABLE);
        verifyNoInteractions(parser, ingestion);
    }

    @Test
    void retriesWithPresentPasswordAndSucceeds() {
        byte[] encrypted = {4, 5};
        MailAttachment attachment = attachment("cifrada.pdf", "application/pdf", encrypted);
        given(reader.read(encrypted, null)).willReturn(PdfReadResult.passwordRequired());
        PdfReadResult unlocked = PdfReadResult.ready(lines("linea"));
        given(reader.read(encrypted, SECRET)).willReturn(unlocked);
        stubParse(unlocked, parsedInvoice(INVOICE_NUMBER), parsedLines(), null);
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(
                List.of(record(ATTACHMENT_ID, "cifrada.pdf", "application/pdf")));

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.present(SECRET)));

        assertThat(result.isSuccess()).isTrue();
        verify(reader).read(encrypted, null);
        verify(reader).read(encrypted, SECRET);
        verify(ingestion).ingest(any(), anyList(), eq(OWNER_GROUP_ID), eq(MESSAGE_ID),
                eq(ATTACHMENT_ID), eq(FILTER_ID));
    }

    @Test
    void reportsInvalidPasswordWhenRetryWithPresentPasswordIsRejected() {
        byte[] encrypted = {4, 5};
        MailAttachment attachment = attachment("cifrada.pdf", "application/pdf", encrypted);
        given(reader.read(encrypted, null)).willReturn(PdfReadResult.passwordRequired());
        given(reader.read(encrypted, SECRET)).willReturn(PdfReadResult.passwordInvalid());

        ProcessingResult invalid = processor.process(
                context(List.of(attachment), ProcessorPassword.present(SECRET)));

        assertThat(invalid.reason()).isEqualTo(IberdrolaInvoiceFailureReasons.PDF_PASSWORD_INVALID);
        verifyNoInteractions(parser, ingestion);
    }

    @Test
    void reportsTextUnavailableWhenPdfHasNoExtractableText() {
        byte[] blank = {6};
        MailAttachment attachment = attachment("vacio.pdf", "application/pdf", blank);
        stubRead(blank, PdfReadResult.textUnavailable());

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.absent()));

        assertThat(result.reason()).isEqualTo(IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        verifyNoInteractions(parser, ingestion);
    }

    @Test
    void returnsParserFailureReasonsNotIberdrolaAndTotalsMismatch() {
        byte[] first = {7};
        byte[] second = {8};
        PdfReadResult firstRead = PdfReadResult.ready(lines("otro"));
        PdfReadResult secondRead = PdfReadResult.ready(lines("iberdrola"));
        stubRead(first, firstRead);
        stubRead(second, secondRead);
        stubParse(firstRead, null, null, IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
        stubParse(secondRead, null, null, IberdrolaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);

        ProcessingResult notIberdrola = processor.process(context(
                List.of(attachment("otro.pdf", "application/pdf", first)),
                ProcessorPassword.absent()));
        ProcessingResult mismatch = processor.process(context(
                List.of(attachment("iberdrola.pdf", "application/pdf", second)),
                ProcessorPassword.absent()));

        assertThat(notIberdrola.reason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
        assertThat(mismatch.reason()).isEqualTo(IberdrolaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
        verifyNoInteractions(ingestion);
    }

    @Test
    void processesMultiplePdfsIndependentlyKeepingValidOnesAndReturningFirstFailure() {
        byte[] validBytes = {10};
        byte[] invalidBytes = {11};
        byte[] secondValidBytes = {12};
        MailAttachment first = attachment("uno.pdf", "application/pdf", validBytes);
        MailAttachment broken = attachment("roto.pdf", "application/pdf", invalidBytes);
        MailAttachment second = attachment("dos.pdf", "application/pdf", secondValidBytes);
        PdfReadResult firstRead = PdfReadResult.ready(lines("uno"));
        PdfReadResult brokenRead = PdfReadResult.ready(lines("roto"));
        PdfReadResult secondRead = PdfReadResult.ready(lines("dos"));
        stubRead(validBytes, firstRead);
        stubRead(invalidBytes, brokenRead);
        stubRead(secondValidBytes, secondRead);
        Invoice firstInvoice = parsedInvoice("INV-1");
        Invoice secondInvoice = parsedInvoice("INV-2");
        stubParse(firstRead, firstInvoice, parsedLines(), null);
        stubParse(brokenRead, null, null, IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
        stubParse(secondRead, secondInvoice, parsedLines(), null);
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(List.of(
                record(1001L, "uno.pdf", "application/pdf"),
                record(1002L, "roto.pdf", "application/pdf"),
                record(1003L, "dos.pdf", "application/pdf")));

        ProcessingResult result = processor.process(context(
                List.of(first, broken, second), ProcessorPassword.absent()));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.reason()).isEqualTo(IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
        verify(ingestion).ingest(eq(firstInvoice), anyList(), eq(OWNER_GROUP_ID),
                eq(MESSAGE_ID), eq(1001L), eq(FILTER_ID));
        verify(ingestion).ingest(eq(secondInvoice), anyList(), eq(OWNER_GROUP_ID),
                eq(MESSAGE_ID), eq(1003L), eq(FILTER_ID));
        verify(ingestion, org.mockito.Mockito.times(2)).ingest(
                any(), anyList(), any(), any(), any(), any());
    }

    @Test
    void returnsSuccessWhenAllPdfsAreValid() {
        byte[] firstBytes = {13};
        byte[] secondBytes = {14};
        PdfReadResult firstRead = PdfReadResult.ready(lines("uno"));
        PdfReadResult secondRead = PdfReadResult.ready(lines("dos"));
        stubRead(firstBytes, firstRead);
        stubRead(secondBytes, secondRead);
        stubParse(firstRead, parsedInvoice("INV-1"), parsedLines(), null);
        stubParse(secondRead, parsedInvoice("INV-2"), parsedLines(), null);
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(List.of(
                record(2001L, "uno.pdf", "application/pdf"),
                record(2002L, "dos.pdf", "application/pdf")));

        ProcessingResult result = processor.process(context(
                List.of(attachment("uno.pdf", "application/pdf", firstBytes),
                        attachment("dos.pdf", "application/pdf", secondBytes)),
                ProcessorPassword.absent()));

        assertThat(result.isSuccess()).isTrue();
        verify(ingestion, org.mockito.Mockito.times(2)).ingest(
                any(), anyList(), any(), any(), any(), any());
    }

    @Test
    void logsNeverIncludeSensitiveContentOrPassword() {
        Logger logger = (Logger) LoggerFactory.getLogger(IberdrolaElectricityBillProcessor.class);
        appender.start();
        logger.addAppender(appender);
        byte[] bytes = {15};
        MailAttachment attachment =
                attachment("factura-secreta-centinela.pdf", "application/pdf", bytes);
        PdfReadResult read = PdfReadResult.ready(lines("linea"));
        stubRead(bytes, read);
        stubParse(read, parsedInvoice("INV-CENTINELA"), parsedLines(), null);
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(
                List.of(record(ATTACHMENT_ID, "factura-secreta-centinela.pdf", "application/pdf")));

        processor.process(context(List.of(attachment), ProcessorPassword.present(SECRET)));

        assertThat(appender.list).isNotEmpty();
        for (ILoggingEvent event : appender.list) {
            assertThat(event.getFormattedMessage())
                    .doesNotContain(SECRET)
                    .doesNotContain("factura-secreta-centinela")
                    .doesNotContain("INV-CENTINELA")
                    .doesNotContain("TITULAR")
                    .doesNotContain("DIRECCION")
                    .doesNotContain("65.07")
                    .doesNotContain("IBERDROLA CLIENTES");
        }
    }

    @Test
    void failsWhenSourceAttachmentCannotBeResolved() {
        byte[] bytes = {16};
        PdfReadResult read = PdfReadResult.ready(lines("linea"));
        stubRead(bytes, read);
        stubParse(read, parsedInvoice(INVOICE_NUMBER), parsedLines(), null);
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(List.of());

        assertThatThrownBy(() -> processor.process(context(
                List.of(attachment("factura.pdf", "application/pdf", bytes)),
                ProcessorPassword.absent())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("messageId=" + MESSAGE_ID);
    }

    @Test
    void rejectsNullContextAndNullCollaborators() {
        assertThatThrownBy(() -> processor.process(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IberdrolaElectricityBillProcessor(null, parser, ingestion,
                messageRepository)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new IberdrolaElectricityBillProcessor(reader, null, ingestion,
                messageRepository)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new IberdrolaElectricityBillProcessor(reader, parser, null,
                messageRepository)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new IberdrolaElectricityBillProcessor(reader, parser, ingestion,
                null)).isInstanceOf(NullPointerException.class);
    }

    private void stubRead(byte[] content, PdfReadResult result) {
        given(reader.read(eq(content), isNull())).willReturn(result);
    }

    private void stubParse(
            PdfReadResult read,
            Invoice invoice,
            List<InvoiceLine> lines,
            String failureReason) {
        IberdrolaInvoiceParseResult result = failureReason != null
                ? IberdrolaInvoiceParseResult.failure(failureReason)
                : IberdrolaInvoiceParseResult.success(invoice, lines);
        given(parser.parse(read.lines())).willReturn(result);
    }

    private static List<PdfTextLine> lines(String text) {
        return List.of(new PdfTextLine(1, 10, 10, text));
    }

    private static MailProcessingContext context(
            List<MailAttachment> attachments, ProcessorPassword password) {
        MailMessageRecord message = new MailMessageRecord(
                MESSAGE_ID, 10L, "gmail-50", "thread-50", "sender@example.com",
                List.of("dest@example.com"), "Factura", NOW, NOW, true, "snippet");
        MailFilter filter = MailFilter.create(
                10L,
                "facturas",
                null,
                new MailFilterCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "factura"), null, null, null, null),
                "IBERDROLA_ELECTRICITY_BILL",
                5,
                NOW);
        MailFilter withId = new MailFilter(
                FILTER_ID,
                filter.accountId(),
                filter.name(),
                filter.description(),
                filter.criteria(),
                filter.processorCode(),
                filter.processorPasswordEncrypted(),
                filter.periodicityMinutes(),
                filter.active(),
                filter.deleted(),
                filter.createdAt(),
                filter.version());
        return new MailProcessingContext(message, attachments, OWNER_GROUP_ID, withId, password);
    }

    private static MailAttachment attachment(String filename, String mime, byte[] content) {
        return new MailAttachment(filename, mime, content);
    }

    private static MailAttachment attachment(String filename, String mime) {
        return new MailAttachment(filename, mime, new byte[] {1});
    }

    private static MailAttachmentRecord record(Long id, String filename, String mime) {
        return new MailAttachmentRecord(
                id, MESSAGE_ID, "part-" + id, null, filename, mime, 3L, "sha",
                "10/50/" + id + "/" + filename, MailAttachmentStatus.DOWNLOADED, NOW, null);
    }

    private static Invoice parsedInvoice(String number) {
        return new Invoice(
                null,
                null,
                InvoiceSupplier.IBERDROLA,
                InvoiceType.ELECTRICITY,
                number,
                null,
                null,
                null,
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
                null,
                "EUR",
                null,
                null,
                null,
                null);
    }

    private static List<InvoiceLine> parsedLines() {
        return new ArrayList<>(List.of(new InvoiceLine(
                null,
                null,
                InvoiceLineType.INVOICE_TOTAL,
                "TOTAL IMPORTE FACTURA",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                new BigDecimal("65.07"),
                null,
                null,
                0)));
    }
}
