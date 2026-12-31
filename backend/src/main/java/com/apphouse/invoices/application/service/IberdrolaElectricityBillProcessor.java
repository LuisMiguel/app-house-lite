package com.apphouse.invoices.application.service;

import com.apphouse.invoices.domain.model.IberdrolaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.IberdrolaInvoiceParseResult;
import com.apphouse.invoices.domain.port.out.PdfDocumentReader;
import com.apphouse.invoices.domain.service.IberdrolaBillParser;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import java.util.Objects;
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

    private final IberdrolaBillParser parser;
    private final InvoiceIngestionService ingestionService;
    private final PdfInvoiceProcessingSupport support;

    public IberdrolaElectricityBillProcessor(
            PdfDocumentReader pdfDocumentReader,
            IberdrolaBillParser parser,
            InvoiceIngestionService ingestionService,
            MailMessageRepository mailMessageRepository) {
        Objects.requireNonNull(pdfDocumentReader, "PDF document reader is required");
        this.parser = Objects.requireNonNull(parser, "Iberdrola bill parser is required");
        this.ingestionService =
                Objects.requireNonNull(ingestionService, "Invoice ingestion service is required");
        Objects.requireNonNull(mailMessageRepository, "Mail message repository is required");
        this.support = new PdfInvoiceProcessingSupport(
                pdfDocumentReader,
                mailMessageRepository,
                LoggerFactory.getLogger(IberdrolaElectricityBillProcessor.class),
                "Iberdrola",
                new PdfInvoiceProcessingSupport.FailureReasons(
                        IberdrolaInvoiceFailureReasons.NO_PDF_ATTACHMENT,
                        IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE,
                        IberdrolaInvoiceFailureReasons.PDF_PASSWORD_REQUIRED,
                        IberdrolaInvoiceFailureReasons.PDF_PASSWORD_INVALID,
                        IberdrolaInvoiceFailureReasons.PROCESSOR_PASSWORD_UNAVAILABLE));
    }

    @Override
    public String getCode() {
        return CODE;
    }

    @Override
    public ProcessingResult process(MailProcessingContext context) {
        return support.process(context, (ctx, attachmentId, lines) -> {
            IberdrolaInvoiceParseResult parsed = parser.parse(lines);
            if (!parsed.isSuccess()) {
                return parsed.failureReason();
            }
            ingestionService.ingest(
                    parsed.invoice(),
                    parsed.lines(),
                    ctx.ownerGroupId(),
                    ctx.message().id(),
                    attachmentId,
                    ctx.filter().id());
            return null;
        });
    }
}
