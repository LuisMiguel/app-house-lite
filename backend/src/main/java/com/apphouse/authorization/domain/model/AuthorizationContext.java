package com.apphouse.authorization.domain.model;

import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import java.util.Objects;

/**
 * Contexto de autorización resuelto para un actor en una petición: usuario, rol efectivo sobre el
 * módulo del endpoint, tipo de alcance y alcance resuelto. Java puro.
 */
public record AuthorizationContext(
        User actor,
        ModuleRole role,
        ScopeType scopeType,
        AccessScope scope) {

    public AuthorizationContext {
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(role, "role must not be null");
        Objects.requireNonNull(scopeType, "scopeType must not be null");
        Objects.requireNonNull(scope, "scope must not be null");
    }
}
