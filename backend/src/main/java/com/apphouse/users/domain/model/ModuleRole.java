package com.apphouse.users.domain.model;

/**
 * Rol de un usuario sobre un módulo. La ausencia de fila equivale a {@link #NO_ACCESS}.
 */
public enum ModuleRole {
    NO_ACCESS,
    READER,
    ADMIN
}
