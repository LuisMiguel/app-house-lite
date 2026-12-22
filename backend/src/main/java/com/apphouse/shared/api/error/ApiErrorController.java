package com.apphouse.shared.api.error;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador de error propio para las peticiones que llegan al contenedor fuera del
 * {@code @RestControllerAdvice} (SEC-008). Devuelve el mismo modelo {@link ErrorResponse},
 * sin Whitelabel, sin traza y sin mensajes internos.
 */
@RestController
public class ApiErrorController implements ErrorController {

    /**
     * Atiende el despacho de error del contenedor ({@code DispatcherType.ERROR}) y devuelve el
     * {@link ErrorResponse} común. Se enumeran los siete verbos que ya se atendían de forma implícita
     * —los mismos que publica el contrato OpenAPI— porque el despacho de error conserva el método HTTP
     * original de la petición: restringirlo a verbos seguros rompería los 404/405/415/500 originados en
     * {@code POST}, {@code PUT}, {@code PATCH} o {@code DELETE} (ADR-005). {@code TRACE} no se incluye
     * porque no estaba en el contrato ni se despacha a controladores por Spring MVC.
     */
    @RequestMapping(
            value = "/error",
            method = {
                RequestMethod.GET,
                RequestMethod.HEAD,
                RequestMethod.POST,
                RequestMethod.PUT,
                RequestMethod.PATCH,
                RequestMethod.DELETE,
                RequestMethod.OPTIONS
            })
    public ResponseEntity<ErrorResponse> handleError(HttpServletRequest request) {
        HttpStatus status = resolveStatus(request);
        ErrorCode errorCode = resolveErrorCode(status);
        String path = resolvePath(request);
        ErrorResponse body = new ErrorResponse(
                status.value(),
                errorCode.name(),
                errorCode.message(),
                List.of(),
                List.of(),
                Instant.now(),
                path);
        return ResponseEntity.status(status).body(body);
    }

    private HttpStatus resolveStatus(HttpServletRequest request) {
        Object attribute = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        if (attribute instanceof Integer status) {
            HttpStatus resolved = HttpStatus.resolve(status);
            if (resolved != null) {
                return resolved;
            }
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private ErrorCode resolveErrorCode(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> ErrorCode.MALFORMED_REQUEST;
            case UNAUTHORIZED -> ErrorCode.UNAUTHENTICATED;
            case FORBIDDEN -> ErrorCode.FORBIDDEN;
            case NOT_FOUND -> ErrorCode.RESOURCE_NOT_FOUND;
            case METHOD_NOT_ALLOWED -> ErrorCode.METHOD_NOT_ALLOWED;
            case CONFLICT -> ErrorCode.OPTIMISTIC_LOCK_CONFLICT;
            case UNSUPPORTED_MEDIA_TYPE -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
            default -> ErrorCode.INTERNAL_ERROR;
        };
    }

    private String resolvePath(HttpServletRequest request) {
        Object uri = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        return uri instanceof String value ? value : request.getRequestURI();
    }
}
