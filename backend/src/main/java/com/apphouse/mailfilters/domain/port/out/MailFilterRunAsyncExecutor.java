package com.apphouse.mailfilters.domain.port.out;

/**
 * Puerto del ejecutor asíncrono acotado de runs de ejecución de filtros. Un rechazo por cola
 * llena se notifica mediante excepción para tratarlo como fallo controlado del arranque del run.
 */
public interface MailFilterRunAsyncExecutor {

    void execute(Runnable task);
}
