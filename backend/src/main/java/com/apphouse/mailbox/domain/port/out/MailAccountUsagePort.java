package com.apphouse.mailbox.domain.port.out;

/**
 * Puerto para comprobar si una cuenta tiene datos derivados (correos sincronizados o filtros) que
 * impiden eliminarla. Hasta HIST-020/021 el adaptador devuelve {@code false} (RSK-131).
 */
public interface MailAccountUsagePort {

    boolean hasData(Long accountId);
}
