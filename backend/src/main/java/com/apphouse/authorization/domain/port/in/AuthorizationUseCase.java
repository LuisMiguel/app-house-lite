package com.apphouse.authorization.domain.port.in;

import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.users.domain.model.ModuleRole;

/**
 * Puerto de entrada del motor de autorización: resuelve permisos efectivos en cada petición desde
 * los repositorios (sin caché) y expone comprobaciones ordenadas para respetar la precedencia
 * sesión (401) → acceso al módulo (404) → alcance (404) → rol de escritura (403).
 */
public interface AuthorizationUseCase {

    AuthorizationContext authenticate(String actorEmail);

    AuthorizationContext authorizeModule(String actorEmail, String moduleCode);

    void requireScopeAvailable(AuthorizationContext context);

    void requireGroupInScope(AuthorizationContext context, Long groupId);

    void requireElementInScope(AuthorizationContext context, Long ownerGroupId);

    void requireWrite(AuthorizationContext context);

    ModuleRole roleOn(Long userId, String moduleCode);
}
