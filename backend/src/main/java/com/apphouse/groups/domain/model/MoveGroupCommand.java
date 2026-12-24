package com.apphouse.groups.domain.model;

/**
 * Comando inmutable para mover un grupo bajo un nuevo padre con la versión esperada.
 */
public record MoveGroupCommand(Long parentId, int version) {
}
