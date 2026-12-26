package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.port.out.MailFilterHistoryPort;

/**
 * Adaptador inicial de {@link MailFilterHistoryPort}: hasta HIST-023 no existe
 * {@code mail_filter_execution} y devuelve siempre {@code false} (RSK-143). HIST-023 lo sustituirá
 * por la consulta real de histórico de procesado.
 */
public class MailFilterHistoryAdapter implements MailFilterHistoryPort {

    @Override
    public boolean hasProcessingHistory(Long filterId) {
        return false;
    }
}
