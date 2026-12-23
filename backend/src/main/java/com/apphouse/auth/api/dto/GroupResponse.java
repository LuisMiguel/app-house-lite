package com.apphouse.auth.api.dto;

/**
 * Grupo asignado al usuario autenticado en la respuesta de {@code GET /api/v1/auth/me}.
 */
public record GroupResponse(Long id, String name, int version) {
}
