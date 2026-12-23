package com.apphouse.modules.infrastructure.persistence;

import com.apphouse.modules.domain.model.Module;

/**
 * Mapeo explícito entre {@link Module} de dominio y {@link ModuleJpaEntity}.
 */
public class ModuleMapper {

    public Module toDomain(ModuleJpaEntity entity) {
        return new Module(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.isActive(),
                entity.getVersion());
    }

    public ModuleJpaEntity toEntity(Module module) {
        return new ModuleJpaEntity(
                module.id(),
                module.code(),
                module.name(),
                module.description(),
                module.active(),
                module.version());
    }
}
