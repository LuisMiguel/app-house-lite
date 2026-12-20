package com.apphouse.users.infrastructure.persistence;

import java.io.Serializable;
import java.util.Objects;

/**
 * Clave primaria compuesta de {@link UserModuleRoleJpaEntity}.
 */
public class UserModuleRoleId implements Serializable {

    private Long userId;
    private Long moduleId;

    public UserModuleRoleId() {
        // Requerido por JPA
    }

    public UserModuleRoleId(Long userId, Long moduleId) {
        this.userId = userId;
        this.moduleId = moduleId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getModuleId() {
        return moduleId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof UserModuleRoleId that)) {
            return false;
        }
        return Objects.equals(userId, that.userId) && Objects.equals(moduleId, that.moduleId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, moduleId);
    }
}
