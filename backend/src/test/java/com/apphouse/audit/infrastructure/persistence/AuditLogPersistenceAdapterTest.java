package com.apphouse.audit.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.model.AuditLogEntry;
import com.apphouse.audit.domain.model.AuditLogPage;
import com.apphouse.audit.domain.model.AuditLogQuery;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

class AuditLogPersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    private final AuditLogSpringDataRepository repository =
            mock(AuditLogSpringDataRepository.class);
    private final AuditLogMapper mapper = new AuditLogMapper();
    private final AuditLogPersistenceAdapter adapter =
            new AuditLogPersistenceAdapter(repository, mapper);

    @Test
    void savesEventAndReturnsPersistedEntry() {
        AuditEvent event = new AuditEvent(
                1L, AuditActions.GROUP_CREATED, AuditEntityTypes.GROUP, 2L, 3L,
                null, Map.of("name", "New"), NOW);
        when(repository.saveAndFlush(any(AuditLogJpaEntity.class)))
                .thenAnswer(invocation -> {
                    AuditLogJpaEntity entity = invocation.getArgument(0);
                    return new AuditLogJpaEntity(
                            11L, entity.getActorId(), entity.getAction(), entity.getEntityType(),
                            entity.getEntityId(), entity.getGroupId(),
                            entity.getPreviousValue(), entity.getNewValue(),
                            entity.getOccurredAt());
                });

        AuditLogEntry saved = adapter.save(event);

        assertThat(saved.id()).isEqualTo(11L);
        assertThat(saved.action()).isEqualTo(AuditActions.GROUP_CREATED);
        assertThat(saved.newValue()).containsEntry("name", "New");
    }

    @Test
    void findVisibleAppliesAllFiltersAndSortDescending() {
        AuditLogJpaEntity entity = new AuditLogJpaEntity(
                1L, 1L, AuditActions.USER_UPDATED, AuditEntityTypes.USER, 2L, 3L,
                Map.of("firstName", "Old"), Map.of("firstName", "New"), NOW);
        when(repository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity), PageRequest.of(0, 10), 1));
        AuditLogQuery query = new AuditLogQuery(
                1L, AuditActions.USER_UPDATED, NOW.minusSeconds(10), NOW);

        AuditLogPage page = adapter.findVisible(query, Set.of(3L), false, 0, 10);

        assertThat(page.content()).singleElement()
                .satisfies(entry -> assertThat(entry.previousValue())
                        .containsEntry("firstName", "Old"));
        assertThat(page.totalPages()).isEqualTo(1);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue()).isEqualTo(PageRequest.of(
                0, 10, Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id"))));
    }

    @Test
    void findVisibleWithNoOptionalFiltersStillUsesScopeSpecification() {
        when(repository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        adapter.findVisible(new AuditLogQuery(null, null, null, null), Set.of(), true, 0, 20);
        adapter.findVisible(
                new AuditLogQuery(1L, null, null, null), Set.of(3L), false, 0, 20);
        adapter.findVisible(
                new AuditLogQuery(null, AuditActions.GROUP_MOVED, null, null),
                Set.of(3L), false, 0, 20);
        adapter.findVisible(
                new AuditLogQuery(null, null, NOW, null), Set.of(3L), false, 0, 20);
        adapter.findVisible(
                new AuditLogQuery(null, null, null, NOW), Set.of(3L), false, 0, 20);

        verify(repository, times(5)).findAll(any(Specification.class), any(Pageable.class));
    }
}
