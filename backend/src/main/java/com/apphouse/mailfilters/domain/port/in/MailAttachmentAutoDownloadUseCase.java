package com.apphouse.mailfilters.domain.port.in;

/**
 * Caso de uso de descarga programada de adjuntos de correos que coinciden con filtros activos de
 * cuentas conectadas.
 */
public interface MailAttachmentAutoDownloadUseCase {

    int downloadPendingMatches();
}
