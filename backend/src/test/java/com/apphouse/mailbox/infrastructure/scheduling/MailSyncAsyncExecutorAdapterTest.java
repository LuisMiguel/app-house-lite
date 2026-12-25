package com.apphouse.mailbox.infrastructure.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;

class MailSyncAsyncExecutorAdapterTest {

    @Test
    void submitsTaskToDelegateExecutor() {
        List<Runnable> submitted = new ArrayList<>();
        Executor executor = submitted::add;
        MailSyncAsyncExecutorAdapter adapter = new MailSyncAsyncExecutorAdapter(executor);
        boolean[] executed = {false};

        adapter.submit(() -> executed[0] = true);

        assertThat(submitted).hasSize(1);
        submitted.get(0).run();
        assertThat(executed[0]).isTrue();
    }

    @Test
    void rejectsNullTaskAndNullExecutor() {
        MailSyncAsyncExecutorAdapter adapter =
                new MailSyncAsyncExecutorAdapter(Runnable::run);

        assertThatThrownBy(() -> adapter.submit(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Sync task");
        assertThatThrownBy(() -> new MailSyncAsyncExecutorAdapter(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Executor");
    }
}
