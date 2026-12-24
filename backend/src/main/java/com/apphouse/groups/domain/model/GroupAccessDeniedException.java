package com.apphouse.groups.domain.model;

/**
 * Excepción de dominio para una denegación explícita de acceso (por ejemplo, un rol
 * {@code READER} que intenta escribir o un usuario no aprobado).
 */
public class GroupAccessDeniedException extends RuntimeException {

    public GroupAccessDeniedException(String message) {
        super(message);
    }
}
