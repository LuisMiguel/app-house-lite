package com.apphouse.authorization.domain.model;

/**
 * Elemento o grupo inexistente o fuera del alcance visible del actor. Se traduce a 404.
 */
public class ScopeViolationException extends RuntimeException {

    public ScopeViolationException(String message) {
        super(message);
    }
}
