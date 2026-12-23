package com.apphouse.auth.domain.model;

/**
 * Vista de dominio del usuario autenticado actual con su grupo resuelto, si existe.
 * Incluye la versión del usuario y la del grupo para el contrato de modificación.
 */
public record CurrentUser(
        String email,
        String firstName,
        String lastName,
        Long groupId,
        String groupName,
        int version,
        int groupVersion) {

    /**
     * Constructor compatible con la firma anterior sin versiones: delega con versiones 0.
     */
    public CurrentUser(
            String email,
            String firstName,
            String lastName,
            Long groupId,
            String groupName) {
        this(email, firstName, lastName, groupId, groupName, 0, 0);
    }
}
