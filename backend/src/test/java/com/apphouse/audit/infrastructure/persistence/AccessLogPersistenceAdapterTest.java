package com.apphouse.audit.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apphouse.audit.domain.model.AccessLogEntry;
import com.apphouse.audit.domain.model.AccessLogPage;
import com.apphouse.audit.domain.model.AccessLogQuery;
import com.apphouse.audit.domain.model.AccessLogType;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

class AccessLogPersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    private final AccessLogSpringDataRepository repository =
            mock(AccessLogSpringDataRepository.class);
    private final AccessLogMapper mapper = new AccessLogMapper();
    private final AccessLogPersistenceAdapter adapter =
            new AccessLogPersistenceAdapter(repository, mapper);

    @Test
    void savesEntryAndReturnsPersistedId() {
        AccessLogEntry entry = new AccessLogEntry(
                null, 5L, "ada@gmail.com", AccessLogType.LOGIN_OK, NOW, "203.0.113.1", "UA");
        when(repository.saveAndFlush(any(AccessLogJpaEntity.class)))
                .thenAnswer(invocation -> {
                    AccessLogJpaEntity entity = invocation.getArgument(0);
                    return new AccessLogJpaEntity(
                            9L, entity.getUserId(), entity.getEmail(), entity.getEventType(),
                            entity.getOccurredAt(), entity.getIp(), entity.getUserAgent());
                });

        AccessLogEntry saved = adapter.save(entry);

        assertThat(saved.id()).isEqualTo(9L);
        assertThat(saved.email()).isEqualTo("ada@gmail.com");
        assertThat(saved.type()).isEqualTo(AccessLogType.LOGIN_OK);
    }

    @Test
    void findVisibleMapsFiltersScopeAndPagination() {
        AccessLogQuery query = new AccessLogQuery(5L, AccessLogType.LOGIN_OK, NOW.minusSeconds(5), NOW);
        AccessLogJpaEntity entity = new AccessLogJpaEntity(
                1L, 5L, "ada@gmail.com", AccessLogType.LOGIN_OK, NOW, "ip", "ua");
        when(repository.findVisible(
                eq(5L), eq("LOGIN_OK"), eq(query.from()), eq(query.to()),
                eq(List.of(2L, 3L)), eq(true), eq(PageRequest.of(1, 2))))
                .thenReturn(new PageImpl<>(List.of(entity), PageRequest.of(1, 2), 5));

        AccessLogPage page = adapter.findVisible(
                query, new LinkedHashSet<>(List.of(2L, 3L)), true, 1, 2);

        assertThat(page.content()).singleElement()
                .satisfies(entry -> assertThat(entry.email()).isEqualTo("ada@gmail.com"));
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
    }

    @Test
    void findVisibleHandlesNullTypeAndEmptyVisibleGroupsWithSentinel() {
        AccessLogQuery query = new AccessLogQuery(null, null, null, null);
        when(repository.findVisible(
                eq(null), eq(null), eq(null), eq(null),
                eq(List.of(-1L)), eq(false), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        AccessLogPage page = adapter.findVisible(query, Set.of(), false, 0, 20);

        assertThat(page.content()).isEmpty();
        verify(repository).findVisible(
                eq(null), eq(null), eq(null), eq(null),
                eq(List.of(-1L)), eq(false), eq(PageRequest.of(0, 20)));
    }
}
