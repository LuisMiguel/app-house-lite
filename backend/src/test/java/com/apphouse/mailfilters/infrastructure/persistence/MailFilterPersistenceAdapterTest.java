package com.apphouse.mailfilters.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.mailfilters.domain.model.AttachmentCriteria;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterNameDuplicatedException;
import com.apphouse.mailfilters.domain.model.MailFilterPage;
import com.apphouse.mailfilters.domain.model.MailFilterQuery;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

class MailFilterPersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant RECEIVED_FROM = Instant.parse("2026-01-01T00:00:00Z");
    private static final MailFilterCriteria CRITERIA = new MailFilterCriteria(
            new TextCriterion(MatchMode.CONTAINS, "@iberdrola.es"),
            new TextCriterion(MatchMode.REGEX, "^Factura"),
            true,
            new AttachmentCriteria(
                    new TextCriterion(MatchMode.CONTAINS, "factura"),
                    new TextCriterion(MatchMode.EQUALS, "application/pdf")),
            RECEIVED_FROM);

    private final MailFilterSpringDataRepository repository =
            mock(MailFilterSpringDataRepository.class);
    private final MailFilterCriteriaJsonMapper criteriaMapper =
            new MailFilterCriteriaJsonMapper();
    private final MailFilterMapper mapper = new MailFilterMapper(criteriaMapper);
    private final MailFilterPersistenceAdapter adapter =
            new MailFilterPersistenceAdapter(repository, mapper);

    @Test
    void saveMapsEntityAndResult() {
        MailFilter filter = filter();
        given(repository.saveAndFlush(any(MailFilterJpaEntity.class))).willAnswer(invocation -> {
            MailFilterJpaEntity entity = invocation.getArgument(0);
            return new MailFilterJpaEntity(
                    5L, entity.getAccountId(), entity.getName(), entity.getDescription(),
                    entity.getCriteria(), entity.getProcessorCode(),
                    entity.getProcessorPasswordEncrypted(),
                    entity.getPeriodicityMinutes(), entity.isActive(), entity.isDeleted(),
                    entity.getCreatedAt(), 1);
        });

        MailFilter saved = adapter.save(filter);

        ArgumentCaptor<MailFilterJpaEntity> captor =
                ArgumentCaptor.forClass(MailFilterJpaEntity.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getAccountId()).isEqualTo(3L);
        assertThat(captor.getValue().getCriteria())
                .containsEntry("receivedFrom", "2026-01-01T00:00:00Z");
        assertThat(saved.id()).isEqualTo(5L);
        assertThat(saved.version()).isEqualTo(1);
    }

    @Test
    void saveTranslatesNameUniqueViolationAndPropagatesOthers() {
        MailFilter filter = filter();
        given(repository.saveAndFlush(any(MailFilterJpaEntity.class))).willThrow(
                new DataIntegrityViolationException(
                        "outer",
                        new RuntimeException("duplicate key value violates unique constraint "
                                + "\"ux_mail_filter_account_name\"")));

        assertThatThrownBy(() -> adapter.save(filter))
                .isInstanceOf(MailFilterNameDuplicatedException.class);

        DataIntegrityViolationException failure =
                new DataIntegrityViolationException("fk_mail_filter_account");
        given(repository.saveAndFlush(any(MailFilterJpaEntity.class))).willThrow(failure);
        assertThatThrownBy(() -> adapter.save(filter)).isSameAs(failure);
    }

    @Test
    void findsActiveByIdAndChecksAccountUsageAndVisibleNames() {
        MailFilterJpaEntity entity = entity(7L);
        given(repository.findByIdAndDeletedFalse(7L)).willReturn(Optional.of(entity));
        given(repository.existsByAccountId(3L)).willReturn(true);
        given(repository.existsByAccountIdAndDeletedFalseAndNameIgnoreCase(3L, "Factura"))
                .willReturn(true);
        given(repository.existsByAccountIdAndDeletedFalseAndNameIgnoreCaseAndIdNot(
                3L, "Factura", 7L)).willReturn(false);

        assertThat(adapter.findActiveById(7L)).map(MailFilter::id).contains(7L);
        assertThat(adapter.findActiveById(8L)).isEmpty();
        assertThat(adapter.existsByAccountIdIncludingDeleted(3L)).isTrue();
        assertThat(adapter.existsByAccountIdIncludingDeleted(4L)).isFalse();
        assertThat(adapter.existsVisibleName(3L, "Factura", null)).isTrue();
        assertThat(adapter.existsVisibleName(3L, "Factura", 7L)).isFalse();
    }

    @Test
    void findActiveByAccountIdMapsActiveNonDeletedMatches() {
        MailFilterJpaEntity first = entity(7L);
        MailFilterJpaEntity second = entity(8L);
        given(repository.findByAccountIdAndActiveTrueAndDeletedFalseOrderByIdAsc(3L))
                .willReturn(List.of(first, second));
        given(repository.findByAccountIdAndActiveTrueAndDeletedFalseOrderByIdAsc(4L))
                .willReturn(List.of());

        assertThat(adapter.findActiveByAccountId(3L))
                .extracting(MailFilter::id)
                .containsExactly(7L, 8L);
        assertThat(adapter.findActiveByAccountId(4L)).isEmpty();
        verify(repository).findByAccountIdAndActiveTrueAndDeletedFalseOrderByIdAsc(3L);
    }

    @Test
    void findAllActiveMapsActiveNonDeletedFiltersFromAllAccounts() {
        given(repository.findByActiveTrueAndDeletedFalseOrderByIdAsc())
                .willReturn(List.of(entity(7L), entity(9L)));

        assertThat(adapter.findAllActive())
                .extracting(MailFilter::id)
                .containsExactly(7L, 9L);
        verify(repository).findByActiveTrueAndDeletedFalseOrderByIdAsc();
    }

    @Test
    void findVisiblePageFiltersByScopeSortsByIdAscendingAndPaginates() {
        Page<MailFilterJpaEntity> springPage = new PageImpl<>(
                List.of(entity(1L), entity(2L)), PageRequest.of(0, 2), 5);
        given(repository.findAll(any(Specification.class), any(Pageable.class)))
                .willReturn(springPage);

        MailFilterPage page = adapter.findVisiblePage(
                Set.of(3L, 4L), new MailFilterQuery(3L, true, 0, 2));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(2);
        assertThat(pageable.getValue().getSort().getOrderFor("id").getDirection().isAscending())
                .isTrue();
        assertThat(page.content()).extracting(MailFilter::id).containsExactly(1L, 2L);
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(2);

        assertThatThrownBy(() -> adapter.findVisiblePage(Set.of(3L), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deleteByIdDeletesAndFlushes() {
        adapter.deleteById(9L);

        verify(repository).deleteById(9L);
        verify(repository).flush();
    }

    @Test
    void mapperCopiesAllFieldsBothWays() {
        MailFilterJpaEntity entity = entity(11L);
        MailFilter domain = mapper.toDomain(entity);
        MailFilterJpaEntity back = mapper.toEntity(domain);

        assertThat(domain.id()).isEqualTo(11L);
        assertThat(domain.accountId()).isEqualTo(3L);
        assertThat(domain.name()).isEqualTo("Factura Luz");
        assertThat(domain.description()).isNull();
        assertThat(domain.criteria()).isEqualTo(CRITERIA);
        assertThat(domain.processorCode()).isEqualTo("EXAMPLE_LIGHT_INVOICE");
        assertThat(domain.periodicityMinutes()).isEqualTo(5);
        assertThat(domain.active()).isTrue();
        assertThat(domain.deleted()).isFalse();
        assertThat(domain.createdAt()).isEqualTo(NOW);
        assertThat(domain.version()).isEqualTo(2);
        assertThat(back.getId()).isEqualTo(11L);
        assertThat(back.getAccountId()).isEqualTo(3L);
        assertThat(back.getName()).isEqualTo("Factura Luz");
        assertThat(back.getCriteria()).containsEntry("hasAttachment", true);
        assertThat(back.getProcessorCode()).isEqualTo("EXAMPLE_LIGHT_INVOICE");
        assertThat(back.getPeriodicityMinutes()).isEqualTo(5);
        assertThat(back.isActive()).isTrue();
        assertThat(back.isDeleted()).isFalse();
        assertThat(back.getCreatedAt()).isEqualTo(NOW);
        assertThat(back.getVersion()).isEqualTo(2);
    }

    private static MailFilter filter() {
        return MailFilter.create(
                3L, "Factura Luz", null, CRITERIA, "EXAMPLE_LIGHT_INVOICE", 5, NOW);
    }

    private MailFilterJpaEntity entity(Long id) {
        return new MailFilterJpaEntity(
                id, 3L, "Factura Luz", null,
                criteriaMapper.toMap(CRITERIA),
                "EXAMPLE_LIGHT_INVOICE", null, 5, true, false, NOW, 2);
    }
}
