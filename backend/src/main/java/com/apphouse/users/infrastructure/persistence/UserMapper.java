package com.apphouse.users.infrastructure.persistence;

import com.apphouse.users.domain.model.User;

/**
 * Mapeo explícito entre {@link User} de dominio y {@link UserJpaEntity}.
 */
public class UserMapper {

    public User toDomain(UserJpaEntity entity) {
        return new User(
                entity.getId(),
                entity.getEmail(),
                entity.getFirstName(),
                entity.getLastName(),
                entity.getStatus(),
                entity.getGroupId(),
                entity.getCreatedAt(),
                entity.getApprovedAt(),
                entity.getLastAccessAt(),
                entity.getVersion());
    }

    public UserJpaEntity toEntity(User user) {
        return new UserJpaEntity(
                user.id(),
                user.email(),
                user.firstName(),
                user.lastName(),
                user.status(),
                user.groupId(),
                user.createdAt(),
                user.approvedAt(),
                user.lastAccessAt(),
                user.version());
    }
}
