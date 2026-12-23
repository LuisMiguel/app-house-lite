package com.apphouse.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class UserMapperTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-19T10:00:00Z");
    private static final Instant APPROVED_AT = Instant.parse("2026-12-19T11:00:00Z");
    private static final Instant LAST_ACCESS_AT = Instant.parse("2026-12-19T12:00:00Z");

    private final UserMapper mapper = new UserMapper();

    @Test
    void mapsEntityToDomain() {
        UserJpaEntity entity = new UserJpaEntity(
                1L,
                "user@example.com",
                "Jane",
                "Doe",
                UserStatus.APPROVED,
                5L,
                CREATED_AT,
                APPROVED_AT,
                LAST_ACCESS_AT,
                3);

        User user = mapper.toDomain(entity);

        assertThat(user.id()).isEqualTo(1L);
        assertThat(user.email()).isEqualTo("user@example.com");
        assertThat(user.firstName()).isEqualTo("Jane");
        assertThat(user.lastName()).isEqualTo("Doe");
        assertThat(user.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(user.groupId()).isEqualTo(5L);
        assertThat(user.createdAt()).isEqualTo(CREATED_AT);
        assertThat(user.approvedAt()).isEqualTo(APPROVED_AT);
        assertThat(user.lastAccessAt()).isEqualTo(LAST_ACCESS_AT);
        assertThat(user.version()).isEqualTo(3);
    }

    @Test
    void mapsDomainToEntity() {
        User user = new User(
                2L,
                "User@Example.COM",
                "Jane",
                "Doe",
                UserStatus.PENDING,
                null,
                CREATED_AT,
                null,
                null,
                4);

        UserJpaEntity entity = mapper.toEntity(user);

        assertThat(entity.getId()).isEqualTo(2L);
        assertThat(entity.getEmail()).isEqualTo("user@example.com");
        assertThat(entity.getFirstName()).isEqualTo("Jane");
        assertThat(entity.getLastName()).isEqualTo("Doe");
        assertThat(entity.getStatus()).isEqualTo(UserStatus.PENDING);
        assertThat(entity.getGroupId()).isNull();
        assertThat(entity.getCreatedAt()).isEqualTo(CREATED_AT);
        assertThat(entity.getApprovedAt()).isNull();
        assertThat(entity.getLastAccessAt()).isNull();
        assertThat(entity.getVersion()).isEqualTo(4);
    }
}
