package com.apphouse.mailfilters.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apphouse.mailfilters.domain.model.MailFilterExecution;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionPage;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionView;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

class MailFilterExecutionPersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant NEXT = Instant.parse("2026-12-26T10:05:00Z");
    private static final Instant RECEIVED = Instant.parse("2026-12-20T08:00:00Z");

    private final MailFilterExecutionSpringDataRepository repository =
            mock(MailFilterExecutionSpringDataRepository.class);
    private final MailFilterExecutionMapper mapper = new MailFilterExecutionMapper();
    private final MailFilterExecutionPersistenceAdapter adapter =
            new MailFilterExecutionPersistenceAdapter(repository, mapper);

    @Test
    void saveMapsEntityAndResult() {
        MailFilterExecution execution = MailFilterExecution.pending(3L, 7L, NOW);
        given(repository.saveAndFlush(any(MailFilterExecutionJpaEntity.class))).willAnswer(
                invocation -> invocation.getArgument(0));

        MailFilterExecution saved = adapter.save(execution);

        ArgumentCaptor<MailFilterExecutionJpaEntity> captor =
                ArgumentCaptor.forClass(MailFilterExecutionJpaEntity.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getFilterId()).isEqualTo(3L);
        assertThat(captor.getValue().getMessageId()).isEqualTo(7L);
        assertThat(captor.getValue().getStatus()).isEqualTo(MailFilterExecutionStatus.PENDING);
        assertThat(saved).isEqualTo(execution);
        assertThatThrownBy(() -> adapter.save(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findAndFindStatusUseCompositeKeyAndValidateArguments() {
        MailFilterExecutionJpaEntity entity = new MailFilterExecutionJpaEntity(
                3L, 7L, MailFilterExecutionStatus.ERROR, 2, "PROCESSOR_EXCEPTION", NOW, NEXT, null);
        given(repository.findById(new MailFilterExecutionId(3L, 7L)))
                .willReturn(Optional.of(entity));

        assertThat(adapter.find(3L, 7L)).map(MailFilterExecution::status)
                .contains(MailFilterExecutionStatus.ERROR);
        assertThat(adapter.find(3L, 8L)).isEmpty();
        assertThat(adapter.findStatus(3L, 7L)).contains(MailFilterExecutionStatus.ERROR);
        assertThat(adapter.findStatus(3L, 8L)).isEmpty();

        assertThatThrownBy(() -> adapter.find(null, 7L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.find(3L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.findStatus(null, 7L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.findStatus(3L, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resetForReprocessChoosesScopeAndPassesNow() {
        given(repository.resetAllForReprocess(3L, NOW, MailFilterExecutionStatus.PENDING))
                .willReturn(4);
        given(repository.resetRetryableForReprocess(
                3L, NOW, MailFilterExecutionStatus.PENDING,
                List.of(MailFilterExecutionStatus.ERROR, MailFilterExecutionStatus.FAILED)))
                .willReturn(2);

        assertThat(adapter.resetForReprocess(3L, true, NOW)).isEqualTo(4);
        verify(repository).resetAllForReprocess(3L, NOW, MailFilterExecutionStatus.PENDING);

        assertThat(adapter.resetForReprocess(3L, false, NOW)).isEqualTo(2);
        verify(repository).resetRetryableForReprocess(
                3L, NOW, MailFilterExecutionStatus.PENDING,
                List.of(MailFilterExecutionStatus.ERROR, MailFilterExecutionStatus.FAILED));

        assertThatThrownBy(() -> adapter.resetForReprocess(null, true, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.resetForReprocess(3L, true, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findPageUsesJoinProjectionWithAndWithoutStatusFilter() {
        MailFilterExecutionViewRow row = new MailFilterExecutionViewRow(
                7L, MailFilterExecutionStatus.PROCESSED, 1, null, NOW, null, NOW,
                "Invoice subject", "sender@example.com", RECEIVED);
        Page<MailFilterExecutionViewRow> springPage = new PageImpl<>(
                List.of(row), PageRequest.of(0, 20), 1);
        when(repository.findViewsByFilterId(any(Long.class), any(Pageable.class)))
                .thenReturn(springPage);
        when(repository.findViewsByFilterIdAndStatus(
                any(Long.class), any(MailFilterExecutionStatus.class), any(Pageable.class)))
                .thenReturn(springPage);

        MailFilterExecutionPage all = adapter.findPage(3L, null, 0, 20);
        MailFilterExecutionPage filtered =
                adapter.findPage(3L, MailFilterExecutionStatus.PROCESSED, 1, 5);

        assertThat(all.content()).containsExactly(new MailFilterExecutionView(
                7L, MailFilterExecutionStatus.PROCESSED, 1, null, NOW, null, NOW,
                "Invoice subject", "sender@example.com", RECEIVED));
        assertThat(all.page()).isZero();
        assertThat(all.size()).isEqualTo(20);
        assertThat(all.totalElements()).isEqualTo(1);
        assertThat(all.totalPages()).isEqualTo(1);
        assertThat(filtered.page()).isEqualTo(1);
        assertThat(filtered.size()).isEqualTo(5);

        ArgumentCaptor<Pageable> allPageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findViewsByFilterId(
                org.mockito.ArgumentMatchers.eq(3L), allPageable.capture());
        assertThat(allPageable.getValue().getPageNumber()).isZero();
        assertThat(allPageable.getValue().getPageSize()).isEqualTo(20);

        verify(repository).findViewsByFilterIdAndStatus(
                org.mockito.ArgumentMatchers.eq(3L),
                org.mockito.ArgumentMatchers.eq(MailFilterExecutionStatus.PROCESSED),
                allPageable.capture());

        assertThatThrownBy(() -> adapter.findPage(null, null, 0, 20))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void countByStatusGroupsCountsIntoEnumMap() {
        given(repository.countByStatus(3L)).willReturn(List.of(
                new Object[] {MailFilterExecutionStatus.PROCESSED, 5L},
                new Object[] {MailFilterExecutionStatus.ERROR, 2}));
        given(repository.countByStatus(4L)).willReturn(List.of());

        Map<MailFilterExecutionStatus, Long> counts = adapter.countByStatus(3L);

        assertThat(counts).containsEntry(MailFilterExecutionStatus.PROCESSED, 5L)
                .containsEntry(MailFilterExecutionStatus.ERROR, 2L)
                .hasSize(2);
        assertThat(adapter.countByStatus(4L)).isEmpty();
        assertThatThrownBy(() -> adapter.countByStatus(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void existsByFilterIdDelegatesAndValidates() {
        given(repository.existsByFilterId(3L)).willReturn(true);
        given(repository.existsByFilterId(4L)).willReturn(false);

        assertThat(adapter.existsByFilterId(3L)).isTrue();
        assertThat(adapter.existsByFilterId(4L)).isFalse();
        assertThatThrownBy(() -> adapter.existsByFilterId(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mapperCopiesAllFieldsBothWaysAndCompositeIdRespectsEquality() {
        MailFilterExecution execution = new MailFilterExecution(
                3L, 7L, MailFilterExecutionStatus.ERROR, 2, "PROCESSOR_EXCEPTION", NOW, NEXT, null);
        MailFilterExecutionJpaEntity entity = mapper.toEntity(execution);
        MailFilterExecution back = mapper.toDomain(entity);

        assertThat(back).isEqualTo(execution);
        assertThat(entity.getFilterId()).isEqualTo(3L);
        assertThat(entity.getMessageId()).isEqualTo(7L);
        assertThat(entity.getStatus()).isEqualTo(MailFilterExecutionStatus.ERROR);
        assertThat(entity.getAttempts()).isEqualTo(2);
        assertThat(entity.getLastError()).isEqualTo("PROCESSOR_EXCEPTION");
        assertThat(entity.getLastAttemptAt()).isEqualTo(NOW);
        assertThat(entity.getNextAttemptAt()).isEqualTo(NEXT);
        assertThat(entity.getProcessedAt()).isNull();

        MailFilterExecutionId id = new MailFilterExecutionId(3L, 7L);
        assertThat(id.getFilterId()).isEqualTo(3L);
        assertThat(id.getMessageId()).isEqualTo(7L);
        assertThat(id).isEqualTo(new MailFilterExecutionId(3L, 7L))
                .hasSameHashCodeAs(new MailFilterExecutionId(3L, 7L))
                .isNotEqualTo(new MailFilterExecutionId(3L, 8L))
                .isNotEqualTo(new MailFilterExecutionId(4L, 7L))
                .isNotEqualTo("other");
    }
}
