package com.apphouse.users.infrastructure.persistence;

import com.apphouse.users.domain.model.UserModuleRole;

/**
 * Mapeo explícito entre {@link UserModuleRole} de dominio y {@link UserModuleRoleJpaEntity}.
 */
public class UserModuleRoleMapper {

    public UserModuleRole toDomain(UserModuleRoleJpaEntity entity) {
        return new UserModuleRole(
                entity.getUserId(),
                entity.getModuleId(),
                entity.getRole());
    }

    public UserModuleRoleJpaEntity toEntity(UserModuleRole userModuleRole) {
        return new UserModuleRoleJpaEntity(
                userModuleRole.userId(),
                userModuleRole.moduleId(),
                userModuleRole.role());
    }
}
