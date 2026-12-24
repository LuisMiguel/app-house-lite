package com.apphouse.users.api.dto;

import com.apphouse.users.domain.model.ModuleRole;

/**
 * Rol efectivo de un usuario sobre un módulo en el detalle.
 */
public record UserModuleResponse(String code, String name, ModuleRole role) {
}
