package com.apphouse.authorization.example;

/**
 * Recurso de ejemplo solo para pruebas del motor de autorización: pertenece a un módulo y a un
 * grupo (o sin grupo) y se filtra por el alcance visible del actor.
 */
public record ExampleResource(Long id, String moduleCode, String name, Long groupId) {
}
