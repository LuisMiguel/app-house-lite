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
    CSRF_TOKEN_INVALID(403, "Token CSRF inválido"),
    RESOURCE_NOT_FOUND(404, "Recurso no encontrado"),
    METHOD_NOT_ALLOWED(405, "Metodo no permitido"),
    OPTIMISTIC_LOCK_CONFLICT(409, "El recurso fue modificado por otra operación; recarga y vuelve a intentarlo"),
    SYSTEM_MODULE_PROTECTED(409, "Los módulos del sistema no se pueden desactivar"),
    GROUP_NAME_DUPLICATED(409, "Ya existe un grupo con ese nombre entre sus hermanos"),
    GROUP_CYCLE(409, "El movimiento crearía un ciclo en la jerarquía de grupos"),
    GROUP_MOVE_OUT_OF_SCOPE(409, "El destino del movimiento está fuera del subárbol del usuario"),
    GROUP_HAS_CHILDREN(409, "El grupo tiene grupos hijos y no se puede eliminar"),
    GROUP_HAS_USERS(409, "El grupo tiene usuarios asignados y no se puede eliminar"),
    GROUP_ROOT_PROTECTED(409, "El grupo raíz no se puede mover ni eliminar"),
    INVALID_STATE_TRANSITION(409, "Transición de estado de usuario no permitida"),
    ROLE_EXCEEDS_OWN(403, "El rol solicitado o el rol actual del usuario supera el rol propio en el módulo"),
    SELF_DISABLE_FORBIDDEN(409, "Un administrador no puede deshabilitarse a sí mismo"),
    SELF_ROLE_REDUCTION_FORBIDDEN(409, "Un administrador no puede reducir su propio rol en el módulo users"),
    LAST_ADMIN_PROTECTED(409, "No se puede dejar el módulo users sin ningún administrador aprobado"),
    MAIL_ACCOUNT_HAS_DATA(409, "La cuenta de correo tiene correos sincronizados o filtros y no se puede eliminar"),
    MAIL_ACCOUNT_EMAIL_DUPLICATED(409, "Ya existe una cuenta de correo con ese correo electrónico"),
    MAIL_ACCOUNT_INVALID_STATE_TRANSITION(409, "Transición de estado de la cuenta de correo no permitida"),
    SYNC_IN_PROGRESS(409, "Ya hay una sincronización en curso para la cuenta de correo"),
    FILTER_RUN_IN_PROGRESS(409, "Ya hay una ejecución en curso para el filtro de correo"),
    INVALID_REGEX(400, "Expresión regular del asunto inválida o demasiado larga"),
    MAIL_FILTER_NAME_DUPLICATED(409, "Ya existe un filtro con ese nombre en la cuenta"),
    PROCESSOR_NOT_FOUND(400, "Procesador de correo no encontrado en el catálogo"),
    INVALID_PERIODICITY(400, "Periodicidad del filtro inferior al mínimo permitido"),
    MAIL_FILTER_ACCOUNT_DISABLED(409, "La cuenta de correo del filtro está deshabilitada"),
    MAIL_ACCOUNT_NOT_AVAILABLE(409, "La cuenta de correo no está disponible para recuperar el adjunto"),
    UNSUPPORTED_MEDIA_TYPE(415, "Tipo de contenido no soportado"),
    INTERNAL_ERROR(500, "Error interno"),
    ATTACHMENT_DOWNLOAD_TIMEOUT(504, "La descarga del adjunto superó el tiempo máximo");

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
