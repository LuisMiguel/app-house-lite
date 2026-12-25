package com.apphouse.mailbox.infrastructure.scheduling;

import com.apphouse.mailbox.domain.port.out.MailSyncAsyncExecutor;
import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * Adaptador del ejecutor acotado que despacha las sincronizaciones manuales sin bloquear la
 * respuesta HTTP.
 */
public class MailSyncAsyncExecutorAdapter implements MailSyncAsyncExecutor {

    private final Executor executor;

    public MailSyncAsyncExecutorAdapter(Executor executor) {
        this.executor = Objects.requireNonNull(executor, "Executor is required");
    }

    @Override
    public void submit(Runnable task) {
        if (task == null) {
            throw new IllegalArgumentException("Sync task is required");
        }
        executor.execute(task);
    }
}
