package com.apphouse.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
