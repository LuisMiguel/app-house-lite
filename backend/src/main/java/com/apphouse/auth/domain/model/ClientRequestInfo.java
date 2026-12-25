package com.apphouse.auth.domain.model;

/**
 * Datos de la petición HTTP relevantes para el registro de accesos: IP de la conexión y cabecera
 * User-Agent. Java puro.
 */
public record ClientRequestInfo(String ip, String userAgent) {
}
