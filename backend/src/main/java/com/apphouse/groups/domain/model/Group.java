package com.apphouse.groups.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * Grupo de usuarios con jerarquía padre-hijo. Java puro: sin dependencias de framework.
 *
 * <p>El grupo raíz (parentId nulo) solo se crea por semilla; un grupo nuevo debe indicar padre.
 * Un cambio de padre no puede apuntar al propio grupo ni a uno de sus descendientes.</p>
 */
public record Group(
        Long id,
        String name,
        String description,
        Long parentId,
        Instant createdAt,
        int version) {

    public Group {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Group name must not be blank");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("Group creation date must not be null");
        }
        if (id == null && parentId == null) {
            throw new IllegalArgumentException("A new group cannot be the root group");
        }
    }

    /**
     * Constructor compatible con la firma anterior sin versión: delega con {@code version = 0}.
     */
    public Group(Long id, String name, String description, Long parentId, Instant createdAt) {
        this(id, name, description, parentId, createdAt, 0);
    }

    /**
     * Devuelve una copia con nombre y descripción actualizados y la versión esperada recibida,
     * conservando {@code id}, {@code parentId} y {@code createdAt}. Valida el nombre mediante el
     * constructor canónico.
     */
    public Group withDetails(String newName, String newDescription, int newVersion) {
        return new Group(id, newName, newDescription, parentId, createdAt, newVersion);
    }

    /**
     * Mueve el grupo bajo un nuevo padre validando que no se cree un ciclo.
     *
     * @param newParentId identificador del nuevo grupo padre
     * @param subtreeIdsIncludingSelf identificadores del propio grupo y todos sus descendientes
     * @return copia del grupo con el nuevo padre
     */
    public Group changeParent(Long newParentId, Set<Long> subtreeIdsIncludingSelf) {
        return changeParent(newParentId, subtreeIdsIncludingSelf, version);
    }

    /**
     * Mueve el grupo bajo un nuevo padre con la versión esperada recibida.
     *
     * @param newParentId identificador del nuevo grupo padre
     * @param subtreeIdsIncludingSelf identificadores del propio grupo y todos sus descendientes
     * @param expectedVersion versión con la que se espera guardar el cambios
     * @return copia del grupo con el nuevo padre y la versión recibida
     */
    public Group changeParent(
            Long newParentId, Set<Long> subtreeIdsIncludingSelf, int expectedVersion) {
        if (newParentId == null) {
            throw new InvalidGroupHierarchyException("The new parent is required");
        }
        if (Objects.equals(newParentId, id)) {
            throw new GroupCycleException("A group cannot be its own parent");
        }
        if (subtreeIdsIncludingSelf != null && subtreeIdsIncludingSelf.contains(newParentId)) {
            throw new GroupCycleException("A group cannot be moved under one of its descendants");
        }
        return new Group(id, name, description, newParentId, createdAt, expectedVersion);
    }
}
