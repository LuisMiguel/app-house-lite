package com.apphouse.mailfilters.infrastructure.scheduling;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;

class MailFilterRunAsyncExecutorAdapterTest {

    private final Executor executor = mock(Executor.class);
    private final MailFilterRunAsyncExecutorAdapter adapter =
            new MailFilterRunAsyncExecutorAdapter(executor);

    @Test
    void delegatesTaskToExecutorAndPropagatesRejection() {
        Runnable task = () -> {
        };
        adapter.execute(task);
        verify(executor).execute(task);

        doThrow(new IllegalStateException("queue full")).when(executor).execute(task);
        assertThatThrownBy(() -> adapter.execute(task))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("queue full");
    }

    @Test
    void validatesExecutorAndTask() {
        assertThatThrownBy(() -> new MailFilterRunAsyncExecutorAdapter(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Executor");
        assertThatThrownBy(() -> adapter.execute(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("task");
    }
}
