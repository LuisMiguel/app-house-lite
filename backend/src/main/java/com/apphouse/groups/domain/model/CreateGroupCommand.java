package com.apphouse.groups.domain.model;

/**
 * Comando inmutable para crear un grupo bajo un padre existente del subárbol visible.
 */
public record CreateGroupCommand(String name, String description, Long parentId) {
}
