package com.apphouse.mailfilters.api.dto;

/**
 * Proyección de solo lectura de una cuenta de correo para el selector de filtros: id, nombre,
 * grupo propietario y nombre del grupo si se resuelve. Nunca expone email, token ni estado.
 */
public record MailFilterAccountOptionResponse(
        Long id,
        String name,
        Long groupId,
        String groupName) {
}
