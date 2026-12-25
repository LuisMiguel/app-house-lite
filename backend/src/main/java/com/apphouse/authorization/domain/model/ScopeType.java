package com.apphouse.authorization.domain.model;

/**
 * Tipo de alcance de un módulo: global (catálogo sin elementos de grupo) o limitado al subárbol de
 * grupos del actor. Java puro.
 */
public enum ScopeType {
    GROUP_SUBTREE,
    GLOBAL
}
