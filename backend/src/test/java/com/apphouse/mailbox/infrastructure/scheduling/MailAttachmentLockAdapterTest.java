package com.apphouse.mailbox.infrastructure.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.apphouse.mailbox.domain.port.out.MailAttachmentLock;
import java.time.Duration;
import java.util.Optional;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MailAttachmentLockAdapterTest {

    private final LockProvider lockProvider = mock(LockProvider.class);
    private final SimpleLock simpleLock = mock(SimpleLock.class);

    @Test
    void locksAccountAndAttachmentWithExpectedNamesAndDurations() {
        given(lockProvider.lock(any(LockConfiguration.class)))
                .willReturn(Optional.of(simpleLock));
        MailAttachmentLockAdapter adapter = new MailAttachmentLockAdapter(
                lockProvider,
                Duration.ofMinutes(30),
                Duration.ofSeconds(0),
                Duration.ofMinutes(2));

        Optional<MailAttachmentLock> accountLock = adapter.tryLockAccount(7L);
        Optional<MailAttachmentLock> attachmentLock = adapter.tryLockAttachment(21L);

        assertThat(accountLock).isPresent();
        assertThat(attachmentLock).isPresent();
        ArgumentCaptor<LockConfiguration> captor =
                ArgumentCaptor.forClass(LockConfiguration.class);
        verify(lockProvider, times(2)).lock(captor.capture());
        LockConfiguration accountConfig = captor.getAllValues().get(0);
        assertThat(accountConfig.getName()).isEqualTo("mail-attachment-account-7");
        assertThat(accountConfig.getLockAtMostFor()).isEqualTo(Duration.ofMinutes(30));
        assertThat(accountConfig.getLockAtLeastFor()).isEqualTo(Duration.ZERO);
        LockConfiguration attachmentConfig = captor.getAllValues().get(1);
        assertThat(attachmentConfig.getName()).isEqualTo("mail-attachment-21");
        assertThat(attachmentConfig.getLockAtMostFor()).isEqualTo(Duration.ofMinutes(2));
        assertThat(attachmentConfig.getLockAtLeastFor()).isEqualTo(Duration.ZERO);

        accountLock.get().close();
        accountLock.get().close();
        verify(simpleLock, times(1)).unlock();
    }

    @Test
    void returnsEmptyWhenLockIsHeld() {
        given(lockProvider.lock(any(LockConfiguration.class))).willReturn(Optional.empty());
        MailAttachmentLockAdapter adapter = new MailAttachmentLockAdapter(
                lockProvider,
                Duration.ofMinutes(30),
                Duration.ZERO,
                Duration.ofMinutes(2));

        assertThat(adapter.tryLockAccount(7L)).isEmpty();
        assertThat(adapter.tryLockAttachment(21L)).isEmpty();
        verify(simpleLock, never()).unlock();
    }

    @Test
    void validatesConstructorAndIds() {
        assertThatThrownBy(() -> new MailAttachmentLockAdapter(
                null, Duration.ofMinutes(1), Duration.ZERO, Duration.ofMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("LockProvider");
        assertThatThrownBy(() -> new MailAttachmentLockAdapter(
                lockProvider, Duration.ZERO, Duration.ZERO, Duration.ofMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentLockAdapter(
                lockProvider, Duration.ofMinutes(1), Duration.ofSeconds(-1), Duration.ofMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentLockAdapter(
                lockProvider, Duration.ofMinutes(1), Duration.ZERO, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        MailAttachmentLockAdapter adapter = new MailAttachmentLockAdapter(
                lockProvider, Duration.ofMinutes(1), Duration.ZERO, Duration.ofMinutes(1));
        assertThatThrownBy(() -> adapter.tryLockAccount(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.tryLockAttachment(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(MailAttachmentLockAdapter.accountLockName(7L))
                .isEqualTo("mail-attachment-account-7");
        assertThat(MailAttachmentLockAdapter.attachmentLockName(21L))
                .isEqualTo("mail-attachment-21");
    }
}
