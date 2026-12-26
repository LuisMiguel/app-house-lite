package com.apphouse.mailfilters.domain.port.out;

/**
 * Puerto para consultar si un filtro tiene histórico de procesado. Hasta HIST-023 no existe la
 * tabla {@code mail_filter_execution} y el adaptador inicial devuelve {@code false} (RSK-143).
 */
public interface MailFilterHistoryPort {

    boolean hasProcessingHistory(Long filterId);
}
