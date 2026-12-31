package com.apphouse.invoices.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.notNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.invoices.domain.model.AqualiaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.AqualiaInvoiceParseResult;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDocument;
import com.apphouse.invoices.domain.model.InvoiceDraft;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.model.PdfReadResult;
import com.apphouse.invoices.domain.model.PdfTextLine;
import com.apphouse.invoices.domain.model.WaterInvoiceDetail;
import com.apphouse.invoices.domain.port.out.PdfDocumentReader;
import com.apphouse.invoices.domain.service.AqualiaBillParser;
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
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class AqualiaWaterBillProcessorTest {

    private static final Long MESSAGE_ID = 51L;
    private static final Long FILTER_ID = 8L;
    private static final Long OWNER_GROUP_ID = 98L;
    private static final Long ATTACHMENT_ID = 901L;
    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private static final String SECRET = "centinela-contrasena-aqualia-456";

    private final PdfDocumentReader reader = mock(PdfDocumentReader.class);
    private final AqualiaBillParser parser = mock(AqualiaBillParser.class);
    private final InvoiceIngestionService ingestion = mock(InvoiceIngestionService.class);
    private final MailMessageRepository messageRepository = mock(MailMessageRepository.class);
    private final AqualiaWaterBillProcessor processor =
            new AqualiaWaterBillProcessor(reader, parser, ingestion, messageRepository);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void defaultAttachmentRecords() {
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(
                List.of(record(ATTACHMENT_ID, "factura-aqualia.pdf", "application/pdf")));
    }

    @AfterEach
    void detachAppender() {
        Logger logger = (Logger) LoggerFactory.getLogger(AqualiaWaterBillProcessor.class);
        logger.detachAppender(appender);
    }

    @Test
    void hasStableProcessorCode() {
        assertThat(processor.getCode())
                .isEqualTo(AqualiaWaterBillProcessor.CODE)
                .isEqualTo("AQUALIA_WATER_BILL");
    }

    @Test
    void returnsNoPdfAttachmentWhenThereAreNoPdfAttachments() {
        ProcessingResult empty = processor.process(context(List.of(), ProcessorPassword.absent()));
        ProcessingResult onlyText = processor.process(context(
                List.of(attachment("notas.txt", "text/plain")), ProcessorPassword.absent()));

        assertThat(empty.isSuccess()).isFalse();
        assertThat(empty.reason()).isEqualTo(AqualiaInvoiceFailureReasons.NO_PDF_ATTACHMENT);
        assertThat(onlyText.reason()).isEqualTo(AqualiaInvoiceFailureReasons.NO_PDF_ATTACHMENT);
        verifyNoInteractions(reader, parser, ingestion, messageRepository);
    }

    @Test
    void processesPdfAttachmentAndIngestsDocumentWithResolvedSourceIds() {
        byte[] content = {1, 2, 3};
        MailAttachment attachment = attachment("factura-aqualia.pdf", "application/pdf", content);
        PdfReadResult read = PdfReadResult.ready(lines("aqualia"));
        given(reader.read(content, null)).willReturn(read);
        InvoiceDocument document = document("AGUA-1", "BASURA-1");
        stubParse(read, AqualiaInvoiceParseResult.success(document));

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.absent()));

        assertThat(result.isSuccess()).isTrue();
        verify(ingestion).ingestDocument(
                eq(document), eq(OWNER_GROUP_ID), eq(MESSAGE_ID), eq(ATTACHMENT_ID),
                eq(FILTER_ID));
    }

    @Test
    void selectsPdfByExtensionOrMimeAndResolvesRecordsWhenListsDiffer() {
        byte[] upper = {9};
        MailAttachment byExtension =
                attachment("FACTURA.PDF", "application/octet-stream", upper);
        PdfReadResult read = PdfReadResult.ready(lines("aqualia"));
        given(reader.read(upper, null)).willReturn(read);
        stubParse(read, AqualiaInvoiceParseResult.success(document("AGUA-1", "BASURA-1")));
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(List.of(
                record(1000L, "otro.txt", "text/plain"),
                record(ATTACHMENT_ID, "FACTURA.PDF", "application/octet-stream")));

        ProcessingResult result = processor.process(context(
                List.of(attachment("notas.txt", "text/plain"), byExtension),
                ProcessorPassword.absent()));

        assertThat(result.isSuccess()).isTrue();
        verify(ingestion).ingestDocument(
                any(), eq(OWNER_GROUP_ID), eq(MESSAGE_ID), eq(ATTACHMENT_ID), eq(FILTER_ID));
    }

    @Test
    void findsRecordByFilenameWhenMimeDiffers() {
        byte[] bytes = {10};
        MailAttachment attachment = attachment("factura-aqualia.pdf", "application/pdf", bytes);
        PdfReadResult read = PdfReadResult.ready(lines("aqualia"));
        given(reader.read(bytes, null)).willReturn(read);
        stubParse(read, AqualiaInvoiceParseResult.success(document("AGUA-1", "BASURA-1")));
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(List.of(
                record(1000L, "factura-aqualia.pdf", "application/octet-stream"),
                record(1001L, "factura-aqualia.pdf", "text/plain")));

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.absent()));

        assertThat(result.isSuccess()).isTrue();
        verify(ingestion).ingestDocument(
                any(), eq(OWNER_GROUP_ID), eq(MESSAGE_ID), eq(1000L), eq(FILTER_ID));
    }

    @Test
    void reportsPasswordRequiredWhenContextHasNoPassword() {
        byte[] encrypted = {4, 5};
        MailAttachment attachment = attachment("cifrada.pdf", "application/pdf", encrypted);
        given(reader.read(encrypted, null)).willReturn(PdfReadResult.passwordRequired());

        ProcessingResult absent = processor.process(
                context(List.of(attachment), ProcessorPassword.absent()));
        ProcessingResult nullPassword = processor.process(context(List.of(attachment), null));

        assertThat(absent.reason())
                .isEqualTo(AqualiaInvoiceFailureReasons.PDF_PASSWORD_REQUIRED);
        assertThat(nullPassword.reason())
                .isEqualTo(AqualiaInvoiceFailureReasons.PDF_PASSWORD_REQUIRED);
        verify(reader, times(2)).read(encrypted, null);
        verify(reader, never()).read(eq(encrypted), notNull());
        verifyNoInteractions(parser, ingestion);
    }

    @Test
    void reportsProcessorPasswordUnavailableWhenContextPasswordFailed() {
        byte[] encrypted = {4, 5};
        MailAttachment attachment = attachment("cifrada.pdf", "application/pdf", encrypted);
        given(reader.read(encrypted, null)).willReturn(PdfReadResult.passwordRequired());

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.unavailable()));

        assertThat(result.reason())
                .isEqualTo(AqualiaInvoiceFailureReasons.PROCESSOR_PASSWORD_UNAVAILABLE);
        verifyNoInteractions(parser, ingestion);
    }

    @Test
    void retriesWithPresentPasswordAndSucceeds() {
        byte[] encrypted = {4, 5};
        MailAttachment attachment = attachment("cifrada.pdf", "application/pdf", encrypted);
        given(reader.read(encrypted, null)).willReturn(PdfReadResult.passwordRequired());
        PdfReadResult unlocked = PdfReadResult.ready(lines("aqualia"));
        given(reader.read(encrypted, SECRET)).willReturn(unlocked);
        InvoiceDocument document = document("AGUA-1", "BASURA-1");
        stubParse(unlocked, AqualiaInvoiceParseResult.success(document));
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(
                List.of(record(ATTACHMENT_ID, "cifrada.pdf", "application/pdf")));

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.present(SECRET)));

        assertThat(result.isSuccess()).isTrue();
        verify(reader).read(encrypted, null);
        verify(reader).read(encrypted, SECRET);
        verify(ingestion).ingestDocument(
                eq(document), eq(OWNER_GROUP_ID), eq(MESSAGE_ID), eq(ATTACHMENT_ID),
                eq(FILTER_ID));
    }

    @Test
    void reportsInvalidPasswordWhenRetryWithPresentPasswordIsRejected() {
        byte[] encrypted = {4, 5};
        MailAttachment attachment = attachment("cifrada.pdf", "application/pdf", encrypted);
        given(reader.read(encrypted, null)).willReturn(PdfReadResult.passwordRequired());
        given(reader.read(encrypted, SECRET)).willReturn(PdfReadResult.passwordInvalid());

        ProcessingResult invalid = processor.process(
                context(List.of(attachment), ProcessorPassword.present(SECRET)));

        assertThat(invalid.reason())
                .isEqualTo(AqualiaInvoiceFailureReasons.PDF_PASSWORD_INVALID);
        verifyNoInteractions(parser, ingestion);
    }

    @Test
    void reportsInvalidPasswordWhenReaderRejectsDirectly() {
        byte[] encrypted = {6};
        MailAttachment attachment = attachment("cifrada.pdf", "application/pdf", encrypted);
        given(reader.read(encrypted, null)).willReturn(PdfReadResult.passwordInvalid());

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.absent()));

        assertThat(result.reason())
                .isEqualTo(AqualiaInvoiceFailureReasons.PDF_PASSWORD_INVALID);
        verifyNoInteractions(parser, ingestion);
    }

    @Test
    void reportsTextUnavailableWhenPdfHasNoExtractableText() {
        byte[] blank = {7};
        MailAttachment attachment = attachment("vacio.pdf", "application/pdf", blank);
        given(reader.read(blank, null)).willReturn(PdfReadResult.textUnavailable());

        ProcessingResult result = processor.process(
                context(List.of(attachment), ProcessorPassword.absent()));

        assertThat(result.reason())
                .isEqualTo(AqualiaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        verifyNoInteractions(parser, ingestion);
    }

    @Test
    void returnsParserFailureReasonsNotAqualiaAndTotalsMismatch() {
        byte[] first = {8};
        byte[] second = {9};
        PdfReadResult firstRead = PdfReadResult.ready(lines("otro"));
        PdfReadResult secondRead = PdfReadResult.ready(lines("aqualia"));
        given(reader.read(first, null)).willReturn(firstRead);
        given(reader.read(second, null)).willReturn(secondRead);
        given(parser.parse(firstRead.lines())).willReturn(
                AqualiaInvoiceParseResult.failure(
                        AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE));
        given(parser.parse(secondRead.lines())).willReturn(
                AqualiaInvoiceParseResult.failure(
                        AqualiaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH));

        ProcessingResult notAqualia = processor.process(context(
                List.of(attachment("otro.pdf", "application/pdf", first)),
                ProcessorPassword.absent()));
        ProcessingResult mismatch = processor.process(context(
                List.of(attachment("aqualia.pdf", "application/pdf", second)),
                ProcessorPassword.absent()));

        assertThat(notAqualia.reason())
                .isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        assertThat(mismatch.reason())
                .isEqualTo(AqualiaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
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
        given(reader.read(validBytes, null)).willReturn(firstRead);
        given(reader.read(invalidBytes, null)).willReturn(brokenRead);
        given(reader.read(secondValidBytes, null)).willReturn(secondRead);
        InvoiceDocument firstDocument = document("AGUA-1", "BASURA-1");
        InvoiceDocument secondDocument = document("AGUA-2", "BASURA-2");
        given(parser.parse(firstRead.lines())).willReturn(
                AqualiaInvoiceParseResult.success(firstDocument));
        given(parser.parse(brokenRead.lines())).willReturn(
                AqualiaInvoiceParseResult.failure(
                        AqualiaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH));
        given(parser.parse(secondRead.lines())).willReturn(
                AqualiaInvoiceParseResult.success(secondDocument));
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(List.of(
                record(1001L, "uno.pdf", "application/pdf"),
                record(1002L, "roto.pdf", "application/pdf"),
                record(1003L, "dos.pdf", "application/pdf")));

        ProcessingResult result = processor.process(context(
                List.of(first, broken, second), ProcessorPassword.absent()));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.reason())
                .isEqualTo(AqualiaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
        verify(ingestion).ingestDocument(
                eq(firstDocument), eq(OWNER_GROUP_ID), eq(MESSAGE_ID), eq(1001L), eq(FILTER_ID));
        verify(ingestion).ingestDocument(
                eq(secondDocument), eq(OWNER_GROUP_ID), eq(MESSAGE_ID), eq(1003L), eq(FILTER_ID));
        verify(ingestion, times(2)).ingestDocument(
                any(), any(), any(), any(), any());
    }

    @Test
    void returnsSuccessWhenAllPdfsAreValid() {
        byte[] firstBytes = {13};
        byte[] secondBytes = {14};
        PdfReadResult firstRead = PdfReadResult.ready(lines("uno"));
        PdfReadResult secondRead = PdfReadResult.ready(lines("dos"));
        given(reader.read(firstBytes, null)).willReturn(firstRead);
        given(reader.read(secondBytes, null)).willReturn(secondRead);
        given(parser.parse(firstRead.lines())).willReturn(
                AqualiaInvoiceParseResult.success(document("AGUA-1", "BASURA-1")));
        given(parser.parse(secondRead.lines())).willReturn(
                AqualiaInvoiceParseResult.success(document("AGUA-2", "BASURA-2")));
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(List.of(
                record(2001L, "uno.pdf", "application/pdf"),
                record(2002L, "dos.pdf", "application/pdf")));

        ProcessingResult result = processor.process(context(
                List.of(attachment("uno.pdf", "application/pdf", firstBytes),
                        attachment("dos.pdf", "application/pdf", secondBytes)),
                ProcessorPassword.absent()));

        assertThat(result.isSuccess()).isTrue();
        verify(ingestion, times(2)).ingestDocument(any(), any(), any(), any(), any());
    }

    @Test
    void logsNeverIncludeSensitiveContentOrPassword() {
        Logger logger = (Logger) LoggerFactory.getLogger(AqualiaWaterBillProcessor.class);
        appender.start();
        logger.addAppender(appender);
        byte[] bytes = {15};
        MailAttachment attachment =
                attachment("factura-secreta-centinela.pdf", "application/pdf", bytes);
        PdfReadResult read = PdfReadResult.ready(lines("aqualia"));
        given(reader.read(bytes, null)).willReturn(read);
        InvoiceDocument document = document("AGUA-CENTINELA", "BASURA-CENTINELA");
        stubParse(read, AqualiaInvoiceParseResult.success(document));
        given(messageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(
                List.of(record(ATTACHMENT_ID, "factura-secreta-centinela.pdf", "application/pdf")));

        processor.process(context(List.of(attachment), ProcessorPassword.present(SECRET)));

        assertThat(appender.list).isNotEmpty();
        for (ILoggingEvent event : appender.list) {
            assertThat(event.getFormattedMessage())
                    .doesNotContain(SECRET)
                    .doesNotContain("factura-secreta-centinela")
                    .doesNotContain("AGUA-CENTINELA")
                    .doesNotContain("BASURA-CENTINELA")
                    .doesNotContain("TITULAR ANONIMO")
                    .doesNotContain("CALLE EJEMPLO")
                    .doesNotContain("68.40")
                    .doesNotContain("FCC Aqualia");
        }
    }

    @Test
    void failsWhenSourceAttachmentCannotBeResolved() {
        byte[] bytes = {16};
        PdfReadResult read = PdfReadResult.ready(lines("aqualia"));
        given(reader.read(bytes, null)).willReturn(read);
        stubParse(read, AqualiaInvoiceParseResult.success(document("AGUA-1", "BASURA-1")));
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
        assertThatThrownBy(() -> new AqualiaWaterBillProcessor(null, parser, ingestion,
                messageRepository)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AqualiaWaterBillProcessor(reader, null, ingestion,
                messageRepository)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AqualiaWaterBillProcessor(reader, parser, null,
                messageRepository)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AqualiaWaterBillProcessor(reader, parser, ingestion,
                null)).isInstanceOf(NullPointerException.class);
    }

    private void stubParse(PdfReadResult read, AqualiaInvoiceParseResult result) {
        given(parser.parse(read.lines())).willReturn(result);
    }

    private static List<PdfTextLine> lines(String text) {
        return List.of(new PdfTextLine(1, 10, 10, text));
    }

    private static InvoiceDocument document(String waterNumber, String wasteNumber) {
        WaterInvoiceDetail detail = new WaterInvoiceDetail(
                "10/2026", "M-1", "13", new BigDecimal("2.5"), "INDIVIDUAL", BigDecimal.ZERO,
                LocalDate.of(2026, 5, 18), BigDecimal.ZERO, LocalDate.of(2026, 8, 13),
                BigDecimal.ZERO, "REAL", 87, "DOMESTICA", "UNICA", "DOMESTICA", 1,
                BigDecimal.ZERO, new BigDecimal("0.78"));
        InvoiceLine totalToPay = new InvoiceLine(
                null, null, InvoiceLineType.TOTAL_TO_PAY, "TOTAL A PAGAR", null, null, null,
                null, null, null, null, null, new BigDecimal("68.40"),
                new BigDecimal("68.40"), null, 0);
        Invoice water = new Invoice(
                null, null, InvoiceSupplier.AQUALIA, InvoiceType.WATER, waterNumber,
                "DOC-1", "FCC Aqualia", "A00000001", "TITULAR ANONIMO", "CALLE EJEMPLO 135",
                null, "99999", null, null, null, null, 87, LocalDate.of(2026, 9, 18), null,
                null, null, null, null, new BigDecimal("2.54"), new BigDecimal("24.40"),
                new BigDecimal("68.40"), "EUR", null, null, null, null);
        Invoice waste = new Invoice(
                null, null, InvoiceSupplier.AQUALIA, InvoiceType.WASTE, wasteNumber,
                "DOC-1", "Excmo. Ayto. de Ejemplo", "P0000000A", "TITULAR ANONIMO",
                "CALLE EJEMPLO 135", null, "99999", null, null, null, null, 87,
                LocalDate.of(2026, 9, 18), null, null, null, null, null,
                BigDecimal.ZERO, new BigDecimal("44.00"), new BigDecimal("68.40"), "EUR",
                null, null, null, null);
        return new InvoiceDocument(List.of(
                new InvoiceDraft(water, List.of(totalToPay), detail),
                new InvoiceDraft(waste, List.of(), null)));
    }

    private static MailProcessingContext context(
            List<MailAttachment> attachments, ProcessorPassword password) {
        MailMessageRecord message = new MailMessageRecord(
                MESSAGE_ID, 10L, "gmail-51", "thread-51", "sender@example.com",
                List.of("dest@example.com"), "Factura", NOW, NOW, true, "snippet");
        MailFilter filter = MailFilter.create(
                10L,
                "facturas",
                null,
                new MailFilterCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "factura"), null, null, null, null),
                "AQUALIA_WATER_BILL",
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
}
