package com.apphouse.audit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apphouse.audit.domain.model.AccessLogEntry;
import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.audit.domain.port.out.AccessLogRepository;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AccessLogServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final AccessLogRepository repository = mock(AccessLogRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final AccessLogService service =
            new AccessLogService(repository, userRepository, CLOCK);

    @BeforeEach
    void setUp() {
        when(repository.save(any(AccessLogEntry.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void recordsResolvedUserNormalizesEmailAndTruncatesIpAndUserAgent() {
        User user = new User(7L, "ada@gmail.com", "Ada", "Lovelace", UserStatus.APPROVED, 2L,
                NOW, NOW, null, 0);
        when(userRepository.findByEmail("ada@gmail.com")).thenReturn(Optional.of(user));
        String longIp = "1".repeat(60);
        String longUserAgent = "u".repeat(600);

        service.record(AccessLogType.LOGIN_OK, "  Ada@Gmail.com ", null, longIp, longUserAgent);

        ArgumentCaptor<AccessLogEntry> captor = ArgumentCaptor.forClass(AccessLogEntry.class);
        verify(repository).save(captor.capture());
        AccessLogEntry saved = captor.getValue();
        assertThat(saved.id()).isNull();
        assertThat(saved.userId()).isEqualTo(7L);
        assertThat(saved.email()).isEqualTo("ada@gmail.com");
        assertThat(saved.type()).isEqualTo(AccessLogType.LOGIN_OK);
        assertThat(saved.occurredAt()).isEqualTo(NOW);
        assertThat(saved.ip()).hasSize(45).isEqualTo("1".repeat(45));
        assertThat(saved.userAgent()).hasSize(512).isEqualTo("u".repeat(512));
    }

    @Test
    void usesProvidedOccurredAtAndPreservesNullNetworkFields() {
        Instant earlier = Instant.parse("2026-01-01T00:00:00Z");
        when(userRepository.findByEmail(any())).thenReturn(Optional.empty());

        service.record(AccessLogType.LOGOUT, " nobody@example.com ", earlier, null, null);

        ArgumentCaptor<AccessLogEntry> captor = ArgumentCaptor.forClass(AccessLogEntry.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().occurredAt()).isEqualTo(earlier);
        assertThat(captor.getValue().userId()).isNull();
        assertThat(captor.getValue().email()).isEqualTo("nobody@example.com");
        assertThat(captor.getValue().ip()).isNull();
        assertThat(captor.getValue().userAgent()).isNull();
    }

    @Test
    void invalidEmailIsStoredLowercaseWithoutUserIdAndSkipsUserLookup() {
        service.record(AccessLogType.LOGIN_FAILED, "Not-An-Email", NOW, "203.0.113.1", "UA");

        ArgumentCaptor<AccessLogEntry> captor = ArgumentCaptor.forClass(AccessLogEntry.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().email()).isEqualTo("not-an-email");
        assertThat(captor.getValue().userId()).isNull();
        verify(userRepository, never()).findByEmail(any());
    }

    @Test
    void blankAndNullEmailAreStoredAsNull() {
        service.record(AccessLogType.LOGIN_FAILED, "   ", NOW, null, null);
        service.record(AccessLogType.LOGIN_FAILED, null, NOW, null, null);

        ArgumentCaptor<AccessLogEntry> captor = ArgumentCaptor.forClass(AccessLogEntry.class);
        verify(repository, times(2)).save(captor.capture());
        List<AccessLogEntry> saved = captor.getAllValues();
        assertThat(saved).allMatch(entry -> entry.email() == null && entry.userId() == null);
        verify(userRepository, never()).findByEmail(any());
    }

    @Test
    void nullTypeIsRejected() {
        assertThatThrownBy(() -> service.record(null, "ada@gmail.com", NOW, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
    }
}
