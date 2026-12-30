package com.apphouse.mailbox.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountEmailDuplicatedException;
import com.apphouse.mailbox.domain.model.MailAccountPage;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.port.out.MailFilterUsagePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

class MailAccountPersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant CONNECTED_AT = Instant.parse("2026-12-24T10:00:00Z");

    private final MailAccountSpringDataRepository repository =
            mock(MailAccountSpringDataRepository.class);
    private final MailAccountMapper mapper = new MailAccountMapper();
    private final MailAccountPersistenceAdapter adapter =
            new MailAccountPersistenceAdapter(repository, mapper);

    @Test
    void saveMapsEntityAndResult() {
        MailAccount account = account();
        given(repository.saveAndFlush(any(MailAccountJpaEntity.class))).willAnswer(invocation -> {
            MailAccountJpaEntity entity = invocation.getArgument(0);
            return new MailAccountJpaEntity(
                    5L,
                    entity.getName(),
                    entity.getEmail(),
                    entity.getDescription(),
                    entity.getGroupId(),
                    entity.getStatus(),
                    entity.getRefreshTokenEncrypted(),
                    entity.getConnectedAt(),
                    entity.getLastErrorAt(),
                    entity.getLastErrorMessage(),
                    entity.getCreatedAt(),
                    1);
        });

        MailAccount saved = adapter.save(account);

        ArgumentCaptor<MailAccountJpaEntity> captor =
                ArgumentCaptor.forClass(MailAccountJpaEntity.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getId()).isNull();
        assertThat(captor.getValue().getName()).isEqualTo("Mail");
        assertThat(captor.getValue().getDescription()).isEqualTo("Desc");
        assertThat(captor.getValue().getGroupId()).isEqualTo(3L);
        assertThat(saved.id()).isEqualTo(5L);
        assertThat(saved.version()).isEqualTo(1);
    }

    @Test
    void saveTranslatesEmailUniqueViolationToDomainException() {
        MailAccount account = account();
        given(repository.saveAndFlush(any(MailAccountJpaEntity.class))).willThrow(
                new DataIntegrityViolationException(
                        "outer",
                        new RuntimeException("duplicate key value violates unique constraint "
                                + "\"ux_mail_account_email\"")));

        assertThatThrownBy(() -> adapter.save(account))
                .isInstanceOf(MailAccountEmailDuplicatedException.class);
    }

    @Test
    void savePropagatesOtherIntegrityViolations() {
        MailAccount account = account();
        DataIntegrityViolationException failure =
                new DataIntegrityViolationException("fk_mail_account_group");
        given(repository.saveAndFlush(any(MailAccountJpaEntity.class))).willThrow(failure);

        assertThatThrownBy(() -> adapter.save(account)).isSameAs(failure);
    }

    @Test
    void findsByIdAndEmailIgnoringCase() {
        MailAccountJpaEntity entity = entity(7L);
        given(repository.findById(7L)).willReturn(Optional.of(entity));
        given(repository.findByEmailIgnoreCase("user@gmail.com"))
                .willReturn(Optional.of(entity));

        assertThat(adapter.findById(7L)).map(MailAccount::id).contains(7L);
        assertThat(adapter.findById(8L)).isEmpty();
        assertThat(adapter.findByEmailIgnoreCase("user@gmail.com"))
                .map(MailAccount::email)
                .contains("user@gmail.com");
        assertThat(adapter.findByEmailIgnoreCase("missing@gmail.com")).isEmpty();
    }

    @Test
    void findVisiblePageFiltersByGroupAndSortsByIdAscending() {
        Page<MailAccountJpaEntity> springPage = new PageImpl<>(
                List.of(entity(1L), entity(2L)), PageRequest.of(0, 2), 5);
        given(repository.findAll(any(Specification.class), any(Pageable.class)))
                .willReturn(springPage);

        MailAccountPage page = adapter.findVisiblePage(Set.of(3L, 4L), 0, 2);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(2);
        assertThat(pageable.getValue().getSort().getOrderFor("id").getDirection().isAscending())
                .isTrue();
        assertThat(page.content()).extracting(MailAccount::id).containsExactly(1L, 2L);
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(2);
    }

    @Test
    void findVisibleByGroupIdsFiltersByGroupAndSortsByIdAscending() {
        given(repository.findAll(any(Specification.class), any(Sort.class)))
                .willReturn(List.of(entity(1L), entity(2L)));

        List<MailAccount> accounts = adapter.findVisibleByGroupIds(Set.of(3L, 4L));

        ArgumentCaptor<Sort> sort = ArgumentCaptor.forClass(Sort.class);
        verify(repository).findAll(any(Specification.class), sort.capture());
        assertThat(sort.getValue().getOrderFor("id").getDirection().isAscending()).isTrue();
        assertThat(accounts).extracting(MailAccount::id).containsExactly(1L, 2L);
    }

    @Test
    void findVisibleByGroupIdsReturnsEmptyListWhenRepositoryFindsNothing() {
        given(repository.findAll(any(Specification.class), any(Sort.class)))
                .willReturn(List.of());

        assertThat(adapter.findVisibleByGroupIds(null)).isEmpty();
    }

    @Test
    void deleteByIdDeletesAndFlushes() {
        adapter.deleteById(9L);

        verify(repository).deleteById(9L);
        verify(repository).flush();
    }

    @Test
    void usageAdapterReportsExistingMessages() {
        com.apphouse.mailbox.domain.port.out.MailMessageRepository mailMessageRepository =
                mock(com.apphouse.mailbox.domain.port.out.MailMessageRepository.class);
        given(mailMessageRepository.existsByAccountId(1L)).willReturn(true);
        given(mailMessageRepository.existsByAccountId(2L)).willReturn(false);
        MailAccountUsageAdapter usage =
                new MailAccountUsageAdapter(mailMessageRepository, accountId -> false);

        assertThat(usage.hasData(1L)).isTrue();
        assertThat(usage.hasData(2L)).isFalse();
    }

    @Test
    void usageAdapterReportsExistingFilters() {
        MailMessageRepository mailMessageRepository = mock(MailMessageRepository.class);
        given(mailMessageRepository.existsByAccountId(1L)).willReturn(false);
        given(mailMessageRepository.existsByAccountId(2L)).willReturn(false);
        MailFilterUsagePort filterUsagePort = mock(MailFilterUsagePort.class);
        given(filterUsagePort.hasFilters(1L)).willReturn(true);
        given(filterUsagePort.hasFilters(2L)).willReturn(false);
        MailAccountUsageAdapter usage =
                new MailAccountUsageAdapter(mailMessageRepository, filterUsagePort);

        assertThat(usage.hasData(1L)).isTrue();
        assertThat(usage.hasData(2L)).isFalse();
    }

    @Test
    void mapperCopiesAllFieldsBothWays() {
        MailAccountJpaEntity entity = entity(11L);
        MailAccount domain = mapper.toDomain(entity);
        MailAccountJpaEntity back = mapper.toEntity(domain);

        assertThat(domain.id()).isEqualTo(11L);
        assertThat(domain.email()).isEqualTo("user@gmail.com");
        assertThat(domain.description()).isEqualTo("Desc");
        assertThat(domain.refreshTokenEncrypted()).isEqualTo("encrypted-token");
        assertThat(domain.connectedAt()).isEqualTo(CONNECTED_AT);
        assertThat(domain.lastErrorAt()).isEqualTo(NOW);
        assertThat(domain.lastErrorMessage()).isEqualTo("MAIL_ACCOUNT_EMAIL_MISMATCH");
        assertThat(back.getId()).isEqualTo(11L);
        assertThat(back.getDescription()).isEqualTo("Desc");
        assertThat(back.getGroupId()).isEqualTo(3L);
        assertThat(back.getStatus()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(back.getVersion()).isEqualTo(2);
        assertThat(back.getCreatedAt()).isEqualTo(NOW);
    }

    private static MailAccount account() {
        return new MailAccount(
                null, "Mail", "user@gmail.com", "Desc", 3L, MailAccountStatus.PENDING_AUTH, null,
                null, null, null, NOW, 0);
    }

    private static MailAccountJpaEntity entity(Long id) {
        return new MailAccountJpaEntity(
                id, "Mail", "user@gmail.com", "Desc", 3L, MailAccountStatus.CONNECTED,
                "encrypted-token", CONNECTED_AT, NOW, "MAIL_ACCOUNT_EMAIL_MISMATCH", NOW, 2);
    }
}
