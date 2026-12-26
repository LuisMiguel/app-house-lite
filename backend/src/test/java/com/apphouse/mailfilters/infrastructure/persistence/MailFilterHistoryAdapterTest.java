package com.apphouse.mailfilters.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import org.junit.jupiter.api.Test;

class MailFilterHistoryAdapterTest {

    private final MailFilterRunRepository runRepository = mock(MailFilterRunRepository.class);
    private final MailFilterExecutionRepository executionRepository =
            mock(MailFilterExecutionRepository.class);
    private final MailFilterHistoryAdapter adapter =
            new MailFilterHistoryAdapter(runRepository, executionRepository);

    @Test
    void returnsTrueWhenRunsExistWithoutCheckingExecutions() {
        given(runRepository.existsByFilterId(3L)).willReturn(true);

        assertThat(adapter.hasProcessingHistory(3L)).isTrue();
        verify(executionRepository, never()).existsByFilterId(3L);
    }

    @Test
    void returnsTrueWhenExecutionsExist() {
        given(runRepository.existsByFilterId(3L)).willReturn(false);
        given(executionRepository.existsByFilterId(3L)).willReturn(true);

        assertThat(adapter.hasProcessingHistory(3L)).isTrue();
        verify(executionRepository).existsByFilterId(3L);
    }

    @Test
    void returnsFalseWhenNeitherRunsNorExecutionsExist() {
        given(runRepository.existsByFilterId(3L)).willReturn(false);
        given(executionRepository.existsByFilterId(3L)).willReturn(false);

        assertThat(adapter.hasProcessingHistory(3L)).isFalse();
    }

    @Test
    void requiresRepositoriesAndFilterId() {
        assertThatThrownBy(() -> new MailFilterHistoryAdapter(null, executionRepository))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailFilterHistoryAdapter(runRepository, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.hasProcessingHistory(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
