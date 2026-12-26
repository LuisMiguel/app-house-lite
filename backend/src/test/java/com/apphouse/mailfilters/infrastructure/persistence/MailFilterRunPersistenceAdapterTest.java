package com.apphouse.mailfilters.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunInProgressException;
import com.apphouse.mailfilters.domain.model.MailFilterRunPage;
import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

class MailFilterRunPersistenceAdapterTest {

    private static final Instant START = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant END = Instant.parse("2026-12-26T10:05:00Z");

    private final MailFilterRunSpringDataRepository repository =
            mock(MailFilterRunSpringDataRepository.class);
    private final MailFilterRunMapper mapper = new MailFilterRunMapper();
    private final MailFilterRunPersistenceAdapter adapter =
            new MailFilterRunPersistenceAdapter(repository, mapper);

    @Test
    void startRunPersistsNewRunAndReturnsGeneratedId() {
        given(repository.saveAndFlush(any(MailFilterRunJpaEntity.class))).willAnswer(invocation -> {
            MailFilterRunJpaEntity entity = invocation.getArgument(0);
            return new MailFilterRunJpaEntity(
                    10L, entity.getFilterId(), entity.getStartedAt(), entity.getFinishedAt(),
                    entity.getTrigger(), entity.getActorId(), entity.getProcessedCount(),
                    entity.getErrorCount(), entity.getResult());
        });

        MailFilterRun saved = adapter.startRun(MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, null, START));

        ArgumentCaptor<MailFilterRunJpaEntity> captor =
                ArgumentCaptor.forClass(MailFilterRunJpaEntity.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getFilterId()).isEqualTo(3L);
        assertThat(captor.getValue().getTrigger()).isEqualTo(MailFilterRunTrigger.SCHEDULED);
        assertThat(captor.getValue().getFinishedAt()).isNull();
        assertThat(saved.id()).isEqualTo(10L);
        assertThat(saved.filterId()).isEqualTo(3L);
    }

    @Test
    void startRunTranslatesRunningUniqueViolationAndRejectsInvalidInput() {
        given(repository.saveAndFlush(any(MailFilterRunJpaEntity.class))).willThrow(
                new DataIntegrityViolationException(
                        "outer",
                        new RuntimeException("duplicate key value violates unique constraint "
                                + "\"ux_mail_filter_run_filter_running\"")));

        assertThatThrownBy(() -> adapter.startRun(MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, null, START)))
                .isInstanceOf(MailFilterRunInProgressException.class);

        DataIntegrityViolationException failure =
                new DataIntegrityViolationException("fk_mail_filter_run_filter");
        given(repository.saveAndFlush(any(MailFilterRunJpaEntity.class)))
                .willThrow(failure);
        assertThatThrownBy(() -> adapter.startRun(MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, null, START)))
                .isSameAs(failure);

        assertThatThrownBy(() -> adapter.startRun(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.startRun(new MailFilterRun(
                1L, 3L, START, null, MailFilterRunTrigger.SCHEDULED, null, 0, 0, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void finishRunRequiresIdAndPersistsResult() {
        MailFilterRun finished = new MailFilterRun(
                10L, 3L, START, END, MailFilterRunTrigger.SCHEDULED, null, 4, 1,
                MailFilterRunResult.PARTIAL);
        given(repository.saveAndFlush(any(MailFilterRunJpaEntity.class))).willAnswer(invocation -> {
            MailFilterRunJpaEntity entity = invocation.getArgument(0);
            assertThat(entity.getFinishedAt()).isEqualTo(END);
            assertThat(entity.getResult()).isEqualTo(MailFilterRunResult.PARTIAL);
            return entity;
        });

        MailFilterRun saved = adapter.finishRun(finished);

        assertThat(saved).isEqualTo(finished);
        assertThatThrownBy(() -> adapter.finishRun(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.finishRun(MailFilterRun.start(
                3L, MailFilterRunTrigger.SCHEDULED, null, START)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findByIdUnfinishedAndLatestStartedAtDelegateAndMap() {
        MailFilterRunJpaEntity entity = entity(10L);
        given(repository.findById(10L)).willReturn(Optional.of(entity));
        given(repository.findByFilterIdAndFinishedAtIsNullOrderByIdAsc(3L))
                .willReturn(List.of(entity));
        given(repository.findMaxStartedAt(3L)).willReturn(START);
        given(repository.findMaxStartedAt(4L)).willReturn(null);

        assertThat(adapter.findById(10L)).map(MailFilterRun::id).contains(10L);
        assertThat(adapter.findById(11L)).isEmpty();
        assertThat(adapter.findUnfinishedByFilterId(3L))
                .extracting(MailFilterRun::id).containsExactly(10L);
        assertThat(adapter.findLatestStartedAt(3L)).contains(START);
        assertThat(adapter.findLatestStartedAt(4L)).isEmpty();

        assertThatThrownBy(() -> adapter.findById(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.findUnfinishedByFilterId(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.findLatestStartedAt(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findRunsPaginatesAndMapsContent() {
        Page<MailFilterRunJpaEntity> springPage = new PageImpl<>(
                List.of(entity(10L), entity(9L)), PageRequest.of(0, 2), 5);
        given(repository.findByFilterIdOrderByStartedAtDescIdDesc(
                any(Long.class), any(Pageable.class))).willReturn(springPage);

        MailFilterRunPage page = adapter.findRuns(3L, 0, 2);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findByFilterIdOrderByStartedAtDescIdDesc(
                org.mockito.ArgumentMatchers.eq(3L), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(2);
        assertThat(page.content()).extracting(MailFilterRun::id).containsExactly(10L, 9L);
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(2);

        assertThatThrownBy(() -> adapter.findRuns(null, 0, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void existsMethodsDelegateAndValidateFilterId() {
        given(repository.existsByFilterIdAndFinishedAtIsNull(3L)).willReturn(true);
        given(repository.existsByFilterId(3L)).willReturn(true);
        given(repository.existsByFilterId(4L)).willReturn(false);

        assertThat(adapter.existsUnfinishedByFilterId(3L)).isTrue();
        assertThat(adapter.existsUnfinishedByFilterId(4L)).isFalse();
        assertThat(adapter.existsByFilterId(3L)).isTrue();
        assertThat(adapter.existsByFilterId(4L)).isFalse();

        assertThatThrownBy(() -> adapter.existsUnfinishedByFilterId(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.existsByFilterId(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static MailFilterRunJpaEntity entity(Long id) {
        return new MailFilterRunJpaEntity(
                id, 3L, START, null, MailFilterRunTrigger.SCHEDULED, null, 0, 0, null);
    }
}
