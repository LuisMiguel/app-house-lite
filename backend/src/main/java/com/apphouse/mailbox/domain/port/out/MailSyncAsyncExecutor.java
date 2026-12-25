package com.apphouse.mailbox.domain.port.out;

/**
 * Despacha tareas de sincronización manual sin bloquear la respuesta HTTP.
 */
public interface MailSyncAsyncExecutor {

    void submit(Runnable task);
}
