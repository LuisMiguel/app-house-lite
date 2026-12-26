package com.apphouse.mailfilters.infrastructure.scheduling;

import com.apphouse.mailfilters.domain.port.out.MailFilterRunAsyncExecutor;
import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * Adaptador del ejecutor acotado que despacha los runs de filtros sin bloquear la respuesta HTTP.
 * El rechazo por cola llena se propaga como excepción para cerrar el run como fallo controlado.
 */
public class MailFilterRunAsyncExecutorAdapter implements MailFilterRunAsyncExecutor {

    private final Executor executor;

    public MailFilterRunAsyncExecutorAdapter(Executor executor) {
        this.executor = Objects.requireNonNull(executor, "Executor is required");
    }

    @Override
    public void execute(Runnable task) {
        if (task == null) {
            throw new IllegalArgumentException("Mail filter run task is required");
        }
        executor.execute(task);
    }
}
