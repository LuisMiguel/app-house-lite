package com.apphouse.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserQuery;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

class UserPersistenceAdapterTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-19T10:00:00Z");

    private final UserSpringDataRepository repository =
            mock(UserSpringDataRepository.class);
    private final UserPersistenceAdapter adapter =
            new UserPersistenceAdapter(repository, new UserMapper());

    @Test
    void findByEmailNormalizesInputAndMapsResult() {
        UserJpaEntity entity = entity("user@example.com");
        given(repository.findByEmail("user@example.com")).willReturn(Optional.of(entity));

        Optional<User> result = adapter.findByEmail("  User@Example.COM ");

        assertThat(result).map(User::id).contains(1L);
        verify(repository).findByEmail("user@example.com");
    }

    @Test
    void findByEmailPassesNullThrough() {
        given(repository.findByEmail(null)).willReturn(Optional.empty());

        assertThat(adapter.findByEmail(null)).isEmpty();
    }

    @Test
    void findByIdDelegatesAndMaps() {
        given(repository.findById(1L)).willReturn(Optional.of(entity("user@example.com")));

        assertThat(adapter.findById(1L)).map(User::email).contains("user@example.com");
    }

    @Test
    void existsByEmailNormalizesInput() {
        given(repository.existsByEmail("user@example.com")).willReturn(true);

        assertThat(adapter.existsByEmail(" USER@EXAMPLE.COM ")).isTrue();
    }

    @Test
    void existsByGroupIdDelegates() {
        given(repository.existsByGroupId(4L)).willReturn(true);

        assertThat(adapter.existsByGroupId(4L)).isTrue();
    }

    @Test
    void findByGroupIdRequestsPageSortedByIdAndMapsResults() {
        given(repository.findByGroupIdOrderByIdAsc(any(Long.class), any(PageRequest.class)))
                .willReturn(List.of(entity("user@example.com")));

        List<User> users = adapter.findByGroupId(4L, 1, 2);

        ArgumentCaptor<PageRequest> pageableCaptor = ArgumentCaptor.forClass(PageRequest.class);
        verify(repository).findByGroupIdOrderByIdAsc(
                org.mockito.ArgumentMatchers.eq(4L), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(2);
        assertThat(users).extracting(User::email).containsExactly("user@example.com");
    }

    @Test
    void countByGroupIdDelegates() {
        given(repository.countByGroupId(4L)).willReturn(3L);

        assertThat(adapter.countByGroupId(4L)).isEqualTo(3L);
    }

    @Test
    void findVisiblePassesSpecificationAndPaginationAndMapsResults() {
        UserQuery query = new UserQuery(
                UserStatus.APPROVED, Set.of(4L, 5L), true, 5L);
        PageRequest expectedPage = PageRequest.of(1, 2,
                org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.ASC, "id"));
        given(repository.findAll(any(Specification.class), any(PageRequest.class)))
                .willReturn(new PageImpl<>(
                        List.of(entity("user@example.com")), expectedPage, 1));

        List<User> users = adapter.findVisible(query, 1, 2);

        assertThat(users).extracting(User::email).containsExactly("user@example.com");
        ArgumentCaptor<PageRequest> pageCaptor = ArgumentCaptor.forClass(PageRequest.class);
        verify(repository).findAll(any(Specification.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue()).isEqualTo(expectedPage);
    }

    @Test
    void countVisiblePassesSpecificationAndReturnsCount() {
        UserQuery query = new UserQuery(UserStatus.PENDING, Set.of(4L), false, null);
        given(repository.count(any(Specification.class))).willReturn(7L);

        assertThat(adapter.countVisible(query)).isEqualTo(7L);
        verify(repository).count(any(Specification.class));
    }

    @Test
    void findApprovedAdminsForModuleInGroupMapsResults() {
        given(repository.findApprovedAdminsForModuleInGroup("users", 9L))
                .willReturn(List.of(entity("admin@example.com")));

        List<User> admins = adapter.findApprovedAdminsForModuleInGroup("users", 9L);

        assertThat(admins).extracting(User::email).containsExactly("admin@example.com");
    }

    @Test
    void saveMapsEntityAndResult() {
        User user = new User(
                null,
                "New.User@Example.COM",
                "Jane",
                "Doe",
                UserStatus.PENDING,
                null,
                CREATED_AT,
                null,
                null);
        given(repository.saveAndFlush(any(UserJpaEntity.class))).willAnswer(invocation -> {
            UserJpaEntity entity = invocation.getArgument(0);
            return new UserJpaEntity(
                    8L,
                    entity.getEmail(),
                    entity.getFirstName(),
                    entity.getLastName(),
                    entity.getStatus(),
                    entity.getGroupId(),
                    entity.getCreatedAt(),
                    entity.getApprovedAt(),
                    entity.getLastAccessAt(),
                    1);
        });

        User saved = adapter.save(user);

        ArgumentCaptor<UserJpaEntity> captor = ArgumentCaptor.forClass(UserJpaEntity.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("new.user@example.com");
        assertThat(captor.getValue().getId()).isNull();
        assertThat(captor.getValue().getVersion()).isZero();
        assertThat(saved.id()).isEqualTo(8L);
        assertThat(saved.email()).isEqualTo("new.user@example.com");
        assertThat(saved.version()).isEqualTo(1);
    }

    private static UserJpaEntity entity(String email) {
        return new UserJpaEntity(
                1L,
                email,
                "Jane",
                "Doe",
                UserStatus.PENDING,
                null,
                CREATED_AT,
                null,
                null);
    }
}
