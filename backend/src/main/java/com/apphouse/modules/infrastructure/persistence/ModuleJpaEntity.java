package com.apphouse.modules.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Entidad JPA del módulo. Solo existe en infraestructura; el dominio usa {@code Module}.
 */
@Entity
@Table(name = "app_module")
public class ModuleJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, length = 64, unique = true)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    protected ModuleJpaEntity() {
        // Requerido por JPA
    }

    public ModuleJpaEntity(Long id, String code, String name, String description, boolean active) {
        this(id, code, name, description, active, 0);
    }

    public ModuleJpaEntity(
            Long id,
            String code,
            String name,
            String description,
            boolean active,
            int version) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.description = description;
        this.active = active;
        this.version = version;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public boolean isActive() {
        return active;
    }

    public int getVersion() {
        return version;
    }
}
