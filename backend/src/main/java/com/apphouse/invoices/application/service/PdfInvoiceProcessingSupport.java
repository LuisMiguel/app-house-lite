package com.apphouse.invoices.application.service;

import com.apphouse.invoices.domain.model.PdfReadResult;
import com.apphouse.invoices.domain.model.PdfReadStatus;
import com.apphouse.invoices.domain.model.PdfTextLine;
import com.apphouse.invoices.domain.port.out.PdfDocumentReader;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import com.apphouse.mailfilters.domain.processor.ProcessorPassword;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.slf4j.Logger;

/**
 * Soporte compartido por los procesadores de facturas PDF. Selecciona adjuntos PDF, resuelve el
 * {@code attachmentId}, lee el texto aplicando la contraseña redactada del contexto y orquesta el
 * procesado independiente de cada adjunto con logs que solo incluyen ids, estados y motivos
 * estables. Los procesadores aportan el parser y el alta mediante un manejador.
 */
public class PdfInvoiceProcessingSupport {

    private static final String PDF_MIME_TYPE = "application/pdf";
    private static final String PDF_EXTENSION = ".pdf";

    private final PdfDocumentReader pdfDocumentReader;
    private final MailMessageRepository mailMessageRepository;
    private final Logger log;
    private final String processorLabel;
    private final FailureReasons reasons;

    public PdfInvoiceProcessingSupport(
            PdfDocumentReader pdfDocumentReader,
            MailMessageRepository mailMessageRepository,
            Logger log,
            String processorLabel,
            FailureReasons reasons) {
        this.pdfDocumentReader =
                Objects.requireNonNull(pdfDocumentReader, "PDF document reader is required");
        this.mailMessageRepository =
                Objects.requireNonNull(mailMessageRepository, "Mail message repository is required");
        this.log = Objects.requireNonNull(log, "Logger is required");
        this.processorLabel = Objects.requireNonNull(processorLabel, "Processor label is required");
        this.reasons = Objects.requireNonNull(reasons, "Failure reasons are required");
    }

    public ProcessingResult process(MailProcessingContext context, PdfLinesHandler handler) {
        if (context == null) {
            throw new IllegalArgumentException("Mail processing context is required");
        }
        Objects.requireNonNull(handler, "PDF lines handler is required");
        List<SelectedAttachment> pdfAttachments = selectPdfAttachments(context.attachments());
        if (pdfAttachments.isEmpty()) {
            log.info(
                    "{} processor finished filterId={} messageId={} status=FAILED reason={}",
                    processorLabel,
                    filterId(context),
                    messageId(context),
                    reasons.noPdfAttachment());
            return ProcessingResult.failure(reasons.noPdfAttachment());
        }
        List<MailAttachmentRecord> records = resolveRecords(context);
        String firstFailure = null;
        int processed = 0;
        int failed = 0;
        for (SelectedAttachment selected : pdfAttachments) {
            Long attachmentId = resolveAttachmentId(selected, records, context);
            String failure = processPdf(context, selected.attachment(), attachmentId, handler);
            if (failure == null) {
                processed++;
            } else {
                failed++;
                if (firstFailure == null) {
                    firstFailure = failure;
                }
            }
            log.info(
                    "{} processor attachment finished filterId={} messageId={} "
                            + "attachmentId={} status={} reason={}",
                    processorLabel,
                    filterId(context),
                    messageId(context),
                    attachmentId,
                    failure == null ? "OK" : "FAILED",
                    failure == null ? "NONE" : failure);
        }
        log.info(
                "{} processor finished filterId={} messageId={} status={} processed={} failed={}",
                processorLabel,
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
            MailProcessingContext context,
            MailAttachment attachment,
            Long attachmentId,
            PdfLinesHandler handler) {
        ReadOutcome outcome = readWithPassword(context, attachment.content());
        if (outcome.failureReason() != null) {
            return outcome.failureReason();
        }
        return handler.handle(context, attachmentId, outcome.lines());
    }

    private ReadOutcome readWithPassword(MailProcessingContext context, byte[] content) {
        PdfReadResult result = pdfDocumentReader.read(content, null);
        if (result.status() == PdfReadStatus.PASSWORD_REQUIRED) {
            ProcessorPassword password = context.processorPassword();
            ProcessorPassword.State state = password == null ? null : password.state();
            if (state == ProcessorPassword.State.ABSENT || state == null) {
                return ReadOutcome.failure(reasons.pdfPasswordRequired());
            }
            if (state == ProcessorPassword.State.UNAVAILABLE) {
                return ReadOutcome.failure(reasons.processorPasswordUnavailable());
            }
            PdfReadResult unlocked = pdfDocumentReader.read(content, password.reveal());
            if (unlocked.status() == PdfReadStatus.PASSWORD_REQUIRED
                    || unlocked.status() == PdfReadStatus.PASSWORD_INVALID) {
                return ReadOutcome.failure(reasons.pdfPasswordInvalid());
            }
            result = unlocked;
        } else if (result.status() == PdfReadStatus.PASSWORD_INVALID) {
            return ReadOutcome.failure(reasons.pdfPasswordInvalid());
        }
        if (result.status() == PdfReadStatus.TEXT_UNAVAILABLE) {
            return ReadOutcome.failure(reasons.pdfTextUnavailable());
        }
        if (!result.isReady()) {
            return ReadOutcome.failure(reasons.pdfTextUnavailable());
        }
        return new ReadOutcome(null, result.lines());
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
        MailAttachmentRecord record;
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

    /**
     * Manejador del contenido de un PDF listo: devuelve un motivo de fallo estable o {@code null}
     * si el adjunto se procesó correctamente.
     */
    @FunctionalInterface
    public interface PdfLinesHandler {
        String handle(MailProcessingContext context, Long attachmentId, List<PdfTextLine> lines);
    }

    /**
     * Motivos estables que cada procesador aporta para los fallos compartidos de lectura.
     */
    public record FailureReasons(
            String noPdfAttachment,
            String pdfTextUnavailable,
            String pdfPasswordRequired,
            String pdfPasswordInvalid,
            String processorPasswordUnavailable) {
    }

    private record ReadOutcome(String failureReason, List<PdfTextLine> lines) {
        private static ReadOutcome failure(String reason) {
            return new ReadOutcome(reason, List.of());
        }
    }

    private record SelectedAttachment(int index, MailAttachment attachment) {
    }
}
