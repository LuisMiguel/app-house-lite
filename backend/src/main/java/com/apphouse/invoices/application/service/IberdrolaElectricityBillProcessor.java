package com.apphouse.invoices.application.service;

import com.apphouse.invoices.domain.model.IberdrolaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.IberdrolaInvoiceParseResult;
import com.apphouse.invoices.domain.model.PdfReadResult;
import com.apphouse.invoices.domain.model.PdfReadStatus;
import com.apphouse.invoices.domain.model.PdfTextLine;
import com.apphouse.invoices.domain.port.out.PdfDocumentReader;
import com.apphouse.invoices.domain.service.IberdrolaBillParser;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import com.apphouse.mailfilters.domain.processor.ProcessorPassword;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Procesador de facturas eléctricas de Iberdrola ({@code IBERDROLA_ELECTRICITY_BILL}). Procesa
 * cada adjunto PDF de forma independiente: lee el texto con {@link PdfDocumentReader} (aplicando
 * la contraseña redactada del contexto solo si el PDF la pide), parsea con
 * {@link IberdrolaBillParser} y persiste de forma idempotente con
 * {@link InvoiceIngestionService}. Los logs solo incluyen ids, estados y motivos estables; nunca
 * importes, nombres, direcciones, contraseñas ni contenido de adjuntos.
 */
public class IberdrolaElectricityBillProcessor implements MailProcessor {

    public static final String CODE = "IBERDROLA_ELECTRICITY_BILL";

    private static final Logger log =
            LoggerFactory.getLogger(IberdrolaElectricityBillProcessor.class);
    private static final String PDF_MIME_TYPE = "application/pdf";
    private static final String PDF_EXTENSION = ".pdf";

    private final PdfDocumentReader pdfDocumentReader;
    private final IberdrolaBillParser parser;
    private final InvoiceIngestionService ingestionService;
    private final MailMessageRepository mailMessageRepository;

    public IberdrolaElectricityBillProcessor(
            PdfDocumentReader pdfDocumentReader,
            IberdrolaBillParser parser,
            InvoiceIngestionService ingestionService,
            MailMessageRepository mailMessageRepository) {
        this.pdfDocumentReader =
                Objects.requireNonNull(pdfDocumentReader, "PDF document reader is required");
        this.parser = Objects.requireNonNull(parser, "Iberdrola bill parser is required");
        this.ingestionService =
                Objects.requireNonNull(ingestionService, "Invoice ingestion service is required");
        this.mailMessageRepository =
                Objects.requireNonNull(mailMessageRepository, "Mail message repository is required");
    }

    @Override
    public String getCode() {
        return CODE;
    }

    @Override
    public ProcessingResult process(MailProcessingContext context) {
        if (context == null) {
            throw new IllegalArgumentException("Mail processing context is required");
        }
        List<SelectedAttachment> pdfAttachments = selectPdfAttachments(context.attachments());
        if (pdfAttachments.isEmpty()) {
            log.info(
                    "Iberdrola processor finished filterId={} messageId={} status=FAILED reason={}",
                    filterId(context),
                    messageId(context),
                    IberdrolaInvoiceFailureReasons.NO_PDF_ATTACHMENT);
            return ProcessingResult.failure(IberdrolaInvoiceFailureReasons.NO_PDF_ATTACHMENT);
        }
        List<MailAttachmentRecord> records = resolveRecords(context);
        String firstFailure = null;
        int processed = 0;
        int failed = 0;
        for (SelectedAttachment selected : pdfAttachments) {
            Long attachmentId = resolveAttachmentId(selected, records, context);
            String failure = processPdf(context, selected.attachment(), attachmentId);
            if (failure == null) {
                processed++;
            } else {
                failed++;
                if (firstFailure == null) {
                    firstFailure = failure;
                }
            }
            log.info(
                    "Iberdrola processor attachment finished filterId={} messageId={} "
                            + "attachmentId={} status={} reason={}",
                    filterId(context),
                    messageId(context),
                    attachmentId,
                    failure == null ? "OK" : "FAILED",
                    failure == null ? "NONE" : failure);
        }
        log.info(
                "Iberdrola processor finished filterId={} messageId={} status={} processed={} "
                        + "failed={}",
                filterId(context),
                messageId(context),
                failed == 0 ? "OK" : "FAILED",
                processed,
                failed);
        if (firstFailure != null) {
            return ProcessingResult.failure(firstFailure);
        }
        return ProcessingResult.success();
    }

    private String processPdf(
            MailProcessingContext context, MailAttachment attachment, Long attachmentId) {
        byte[] content = attachment.content();
        PdfReadResult result = pdfDocumentReader.read(content, null);
        if (result.status() == PdfReadStatus.PASSWORD_REQUIRED) {
            ProcessorPassword password = context.processorPassword();
            if (password.state() == ProcessorPassword.State.ABSENT) {
                return IberdrolaInvoiceFailureReasons.PDF_PASSWORD_REQUIRED;
            }
            if (password.state() == ProcessorPassword.State.UNAVAILABLE) {
                return IberdrolaInvoiceFailureReasons.PROCESSOR_PASSWORD_UNAVAILABLE;
            }
            PdfReadResult unlocked = pdfDocumentReader.read(content, password.reveal());
            if (unlocked.status() == PdfReadStatus.PASSWORD_REQUIRED
                    || unlocked.status() == PdfReadStatus.PASSWORD_INVALID) {
                return IberdrolaInvoiceFailureReasons.PDF_PASSWORD_INVALID;
            }
            result = unlocked;
        } else if (result.status() == PdfReadStatus.PASSWORD_INVALID) {
            return IberdrolaInvoiceFailureReasons.PDF_PASSWORD_INVALID;
        }
        if (result.status() == PdfReadStatus.TEXT_UNAVAILABLE) {
            return IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE;
        }
        if (!result.isReady()) {
            return IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE;
        }
        List<PdfTextLine> lines = result.lines();
        IberdrolaInvoiceParseResult parsed = parser.parse(lines);
        if (!parsed.isSuccess()) {
            return parsed.failureReason();
        }
        ingestionService.ingest(
                parsed.invoice(),
                parsed.lines(),
                context.ownerGroupId(),
                messageId(context),
                attachmentId,
                filterId(context));
        return null;
    }

    private List<MailAttachmentRecord> resolveRecords(MailProcessingContext context) {
        List<MailAttachmentRecord> records =
                mailMessageRepository.findAttachmentsByMessageId(messageId(context));
        return records == null ? List.of() : records;
    }

    private Long resolveAttachmentId(
            SelectedAttachment selected,
            List<MailAttachmentRecord> records,
            MailProcessingContext context) {
        MailAttachmentRecord record = null;
        if (records.size() == context.attachments().size()) {
            record = records.get(selected.index());
        } else {
            record = findRecordByFilenameAndMime(selected.attachment(), records);
        }
        if (record == null || record.id() == null) {
            throw new IllegalStateException(
                    "Source attachment not resolved for messageId=" + messageId(context));
        }
        return record.id();
    }

    private static MailAttachmentRecord findRecordByFilenameAndMime(
            MailAttachment attachment, List<MailAttachmentRecord> records) {
        for (MailAttachmentRecord record : records) {
            if (record == null) {
                continue;
            }
            boolean sameFilename = Objects.equals(record.filename(), attachment.filename());
            boolean sameMime = record.mimeType() != null
                    && attachment.mimeType() != null
                    && record.mimeType().equalsIgnoreCase(attachment.mimeType());
            if (sameFilename && sameMime) {
                return record;
            }
        }
        if (attachment.filename() != null) {
            for (MailAttachmentRecord record : records) {
                if (record != null && attachment.filename().equalsIgnoreCase(record.filename())) {
                    return record;
                }
            }
        }
        return null;
    }

    private static List<SelectedAttachment> selectPdfAttachments(List<MailAttachment> attachments) {
        List<SelectedAttachment> selected = new ArrayList<>();
        if (attachments == null) {
            return selected;
        }
        for (int i = 0; i < attachments.size(); i++) {
            MailAttachment attachment = attachments.get(i);
            if (attachment != null && isPdf(attachment)) {
                selected.add(new SelectedAttachment(i, attachment));
            }
        }
        return selected;
    }

    private static boolean isPdf(MailAttachment attachment) {
        String mimeType = attachment.mimeType();
        if (mimeType != null && PDF_MIME_TYPE.equalsIgnoreCase(mimeType.trim())) {
            return true;
        }
        String filename = attachment.filename();
        if (filename == null) {
            return false;
        }
        return filename.toLowerCase(Locale.ROOT).endsWith(PDF_EXTENSION);
    }

    private static Long messageId(MailProcessingContext context) {
        return context.message().id();
    }

    private static Long filterId(MailProcessingContext context) {
        return context.filter().id();
    }

    private record SelectedAttachment(int index, MailAttachment attachment) {
    }
}
