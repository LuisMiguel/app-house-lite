package com.apphouse.users.infrastructure.persistence;

import com.apphouse.users.domain.model.ModuleRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/**
 * Entidad JPA de la asignación de rol de un usuario sobre un módulo.
 *
 * <p>Al tener clave primaria compuesta asignada, implementa {@link Persistable} para que
 * {@code save} inserte siempre una asignación nueva en lugar de hacer {@code merge} y
 * sobrescribir silenciosamente una fila existente.</p>
 */
@Entity
@Table(name = "user_module_role")
@IdClass(UserModuleRoleId.class)
public class UserModuleRoleJpaEntity implements Persistable<UserModuleRoleId> {

    @Id
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Id
    @Column(name = "module_id", nullable = false)
    private Long moduleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 16)
    private ModuleRole role;

    @Transient
    private boolean newEntity = true;

    protected UserModuleRoleJpaEntity() {
        // Requerido por JPA
    }

    public UserModuleRoleJpaEntity(Long userId, Long moduleId, ModuleRole role) {
        this.userId = userId;
        this.moduleId = moduleId;
        this.role = role;
    }

    @Override
    public UserModuleRoleId getId() {
        return new UserModuleRoleId(userId, moduleId);
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    @PostLoad
    void markNotNew() {
        this.newEntity = false;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getModuleId() {
        return moduleId;
    }

    public ModuleRole getRole() {
        return role;
    }
}
