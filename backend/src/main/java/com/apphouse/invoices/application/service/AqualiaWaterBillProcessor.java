package com.apphouse.invoices.application.service;

import com.apphouse.invoices.domain.model.AqualiaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.AqualiaInvoiceParseResult;
import com.apphouse.invoices.domain.port.out.PdfDocumentReader;
import com.apphouse.invoices.domain.service.AqualiaBillParser;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import java.util.Objects;
import org.slf4j.LoggerFactory;

/**
 * Procesador de facturas de Aqualia ({@code AQUALIA_WATER_BILL}). Procesa cada adjunto PDF de
 * forma independiente: lee el texto con {@link PdfDocumentReader} (aplicando la contraseña
 * redactada del contexto solo si el PDF la pide), parsea con {@link AqualiaBillParser} y persiste
 * el documento de forma idempotente con {@link InvoiceIngestionService}. Los logs solo incluyen
 * ids, estados y motivos estables; nunca importes, nombres, direcciones, consumos, contraseñas ni
 * contenido de adjuntos.
 */
public class AqualiaWaterBillProcessor implements MailProcessor {

    public static final String CODE = "AQUALIA_WATER_BILL";

    private final AqualiaBillParser parser;
    private final InvoiceIngestionService ingestionService;
    private final PdfInvoiceProcessingSupport support;

    public AqualiaWaterBillProcessor(
            PdfDocumentReader pdfDocumentReader,
            AqualiaBillParser parser,
            InvoiceIngestionService ingestionService,
            MailMessageRepository mailMessageRepository) {
        Objects.requireNonNull(pdfDocumentReader, "PDF document reader is required");
        this.parser = Objects.requireNonNull(parser, "Aqualia bill parser is required");
        this.ingestionService =
                Objects.requireNonNull(ingestionService, "Invoice ingestion service is required");
        Objects.requireNonNull(mailMessageRepository, "Mail message repository is required");
        this.support = new PdfInvoiceProcessingSupport(
                pdfDocumentReader,
                mailMessageRepository,
                LoggerFactory.getLogger(AqualiaWaterBillProcessor.class),
                "Aqualia",
                new PdfInvoiceProcessingSupport.FailureReasons(
                        AqualiaInvoiceFailureReasons.NO_PDF_ATTACHMENT,
                        AqualiaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE,
                        AqualiaInvoiceFailureReasons.PDF_PASSWORD_REQUIRED,
                        AqualiaInvoiceFailureReasons.PDF_PASSWORD_INVALID,
                        AqualiaInvoiceFailureReasons.PROCESSOR_PASSWORD_UNAVAILABLE));
    }

    @Override
    public String getCode() {
        return CODE;
    }

    @Override
    public ProcessingResult process(MailProcessingContext context) {
        return support.process(context, (ctx, attachmentId, lines) -> {
            AqualiaInvoiceParseResult parsed = parser.parse(lines);
            if (!parsed.isSuccess()) {
                return parsed.failureReason();
            }
            ingestionService.ingestDocument(
                    parsed.document(),
                    ctx.ownerGroupId(),
                    ctx.message().id(),
                    attachmentId,
                    ctx.filter().id());
            return null;
        });
    }
}
