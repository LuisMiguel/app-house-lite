package com.apphouse.mailfilters.infrastructure.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.apphouse.mailfilters.domain.port.out.MailFilterRunLock;
import java.time.Duration;
import java.util.Optional;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MailFilterRunLockAdapterTest {

    private final LockProvider lockProvider = mock(LockProvider.class);
    private final SimpleLock simpleLock = mock(SimpleLock.class);

    @Test
    void locksFilterWithExpectedNameAndDurationsAndReleasesIdempotently() {
        given(lockProvider.lock(any(LockConfiguration.class)))
                .willReturn(Optional.of(simpleLock));
        MailFilterRunLockAdapter adapter = new MailFilterRunLockAdapter(
                lockProvider, Duration.ofMinutes(30), Duration.ofSeconds(0));

        Optional<MailFilterRunLock> acquired = adapter.tryLock(7L);

        assertThat(acquired).isPresent();
        ArgumentCaptor<LockConfiguration> captor =
                ArgumentCaptor.forClass(LockConfiguration.class);
        verify(lockProvider).lock(captor.capture());
        LockConfiguration configuration = captor.getValue();
        assertThat(configuration.getName()).isEqualTo("mail-filter-run-7");
        assertThat(configuration.getLockAtMostFor()).isEqualTo(Duration.ofMinutes(30));
        assertThat(configuration.getLockAtLeastFor()).isEqualTo(Duration.ZERO);

        acquired.get().close();
        acquired.get().close();
        verify(simpleLock, times(1)).unlock();
    }

    @Test
    void returnsEmptyWhenLockIsHeld() {
        given(lockProvider.lock(any(LockConfiguration.class))).willReturn(Optional.empty());
        MailFilterRunLockAdapter adapter = new MailFilterRunLockAdapter(
                lockProvider, Duration.ofMinutes(30), Duration.ofSeconds(0));

        assertThat(adapter.tryLock(7L)).isEmpty();
        verify(simpleLock, never()).unlock();
    }

    @Test
    void validatesConstructorArgumentsAndFilterId() {
        assertThatThrownBy(() -> new MailFilterRunLockAdapter(
                null, Duration.ofMinutes(1), Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("LockProvider");
        assertThatThrownBy(() -> new MailFilterRunLockAdapter(
                lockProvider, Duration.ZERO, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lockAtMostFor");
        assertThatThrownBy(() -> new MailFilterRunLockAdapter(
                lockProvider, Duration.ofMinutes(1), Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lockAtLeastFor");
        assertThatThrownBy(() -> new MailFilterRunLockAdapter(
                lockProvider, null, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterRunLockAdapter(
                lockProvider, Duration.ofMinutes(1), null))
                .isInstanceOf(IllegalArgumentException.class);

        MailFilterRunLockAdapter adapter = new MailFilterRunLockAdapter(
                lockProvider, Duration.ofMinutes(1), Duration.ZERO);
        assertThatThrownBy(() -> adapter.tryLock(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(MailFilterRunLockAdapter.lockName(9L)).isEqualTo("mail-filter-run-9");
    }
}
