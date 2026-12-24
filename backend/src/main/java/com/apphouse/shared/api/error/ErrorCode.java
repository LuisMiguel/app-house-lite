package com.apphouse.shared.api.error;

/**
 * Códigos estables de error de la API. Cada código fija su estado HTTP y un mensaje informativo
 * en español; los consumidores deben traducir por {@code code}, nunca por {@code message}.
 */
public enum ErrorCode {

    VALIDATION_ERROR(400, "Error de validación"),
    MALFORMED_REQUEST(400, "Peticion mal formada"),
    UNAUTHENTICATED(401, "No autenticado"),
    FORBIDDEN(403, "Acceso denegado"),
    RESOURCE_NOT_FOUND(404, "Recurso no encontrado"),
    METHOD_NOT_ALLOWED(405, "Metodo no permitido"),
    OPTIMISTIC_LOCK_CONFLICT(409, "El recurso fue modificado por otra operación; recarga y vuelve a intentarlo"),
    SYSTEM_MODULE_PROTECTED(409, "Los módulos del sistema no se pueden desactivar"),
    UNSUPPORTED_MEDIA_TYPE(415, "Tipo de contenido no soportado"),
    INTERNAL_ERROR(500, "Error interno");

    private final int status;
    private final String message;

    ErrorCode(int status, String message) {
        this.status = status;
        this.message = message;
    }

    public int status() {
        return status;
    }

    public String message() {
        return message;
    }
}
