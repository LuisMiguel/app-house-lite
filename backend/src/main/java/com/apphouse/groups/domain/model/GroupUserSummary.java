package com.apphouse.groups.domain.model;

/**
 * Resumen de un usuario perteneciente a un grupo para el listado paginado. Propio de
 * {@code groups.domain} para no depender de {@code users.domain}.
 */
public record GroupUserSummary(
        Long id,
        String email,
        String firstName,
        String lastName,
        String status) {
}
