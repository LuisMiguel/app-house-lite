package com.apphouse.groups.infrastructure.persistence;

import com.apphouse.groups.domain.model.Group;

/**
 * Mapeo explícito entre {@link Group} de dominio y {@link GroupJpaEntity}.
 */
public class GroupMapper {

    public Group toDomain(GroupJpaEntity entity) {
        return new Group(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getParentId(),
                entity.getCreatedAt(),
                entity.getVersion());
    }

    public GroupJpaEntity toEntity(Group group) {
        return new GroupJpaEntity(
                group.id(),
                group.name(),
                group.description(),
                group.parentId(),
                group.createdAt(),
                group.version());
    }
}
