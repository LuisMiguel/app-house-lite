package com.apphouse.shared.api.error;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Manejo global de errores. La traza se registra solo en el log; nunca se expone en la respuesta.
 *
 * <p>Los errores de framework se resuelven con handlers específicos para preservar la semántica
 * HTTP (400/401/403/404/405/409/415/500) en lugar de caer en el catch-all de {@link Exception}
 * (VAL-001). Todos los códigos, estados y mensajes salen de {@link ErrorCode}.</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<ErrorDetail> details = ex.getBindingResult().getFieldErrors().stream()
                .map(this::toDetail)
                .toList();
        List<FieldErrorDetail> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(this::toFieldErrorDetail)
                .toList();
        return build(ErrorCode.VALIDATION_ERROR, details, fieldErrors, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {
        List<ErrorDetail> details = ex.getConstraintViolations().stream()
                .map(violation -> new ErrorDetail(
                        violation.getPropertyPath().toString(),
                        violation.getMessage()))
                .toList();
        List<FieldErrorDetail> fieldErrors = ex.getConstraintViolations().stream()
                .map(this::toFieldErrorDetail)
                .toList();
        return build(ErrorCode.VALIDATION_ERROR, details, fieldErrors, request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return build(ErrorCode.MALFORMED_REQUEST, List.of(), List.of(), request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleMessageNotReadable(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        return build(ErrorCode.MALFORMED_REQUEST, List.of(), List.of(), request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFound(
            NoResourceFoundException ex, HttpServletRequest request) {
        return build(ErrorCode.RESOURCE_NOT_FOUND, List.of(), List.of(), request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return build(ErrorCode.METHOD_NOT_ALLOWED, List.of(), List.of(), request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return build(ErrorCode.UNSUPPORTED_MEDIA_TYPE, List.of(), List.of(), request);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(
            AuthenticationException ex, HttpServletRequest request) {
        return build(ErrorCode.UNAUTHENTICATED, List.of(), List.of(), request);
    }

    @ExceptionHandler(CsrfException.class)
    public ResponseEntity<ErrorResponse> handleCsrfException(
            CsrfException ex, HttpServletRequest request) {
        return build(ErrorCode.CSRF_TOKEN_INVALID, List.of(), List.of(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        return build(ErrorCode.FORBIDDEN, List.of(), List.of(), request);
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, OptimisticLockException.class})
    public ResponseEntity<ErrorResponse> handleOptimisticLockConflict(
            Exception ex, HttpServletRequest request) {
        log.warn("Optimistic lock conflict processing {}", request.getRequestURI());
        return build(ErrorCode.OPTIMISTIC_LOCK_CONFLICT, List.of(), List.of(), request);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(
            ApiException ex, HttpServletRequest request) {
        List<ErrorDetail> details = ex.fieldErrors().stream()
                .map(fieldError -> new ErrorDetail(fieldError.field(), fieldError.message()))
                .toList();
        return build(ex.errorCode(), details, ex.fieldErrors(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception processing {}", request.getRequestURI(), ex);
        return build(ErrorCode.INTERNAL_ERROR, List.of(), List.of(), request);
    }

    private ErrorDetail toDetail(FieldError fieldError) {
        return new ErrorDetail(fieldError.getField(), fieldError.getDefaultMessage());
    }

    private FieldErrorDetail toFieldErrorDetail(FieldError fieldError) {
        return new FieldErrorDetail(
                fieldError.getField(),
                translateConstraintCode(fieldError.getCode()).name(),
                fieldError.getDefaultMessage());
    }

    private FieldErrorDetail toFieldErrorDetail(ConstraintViolation<?> violation) {
        String annotation = violation.getConstraintDescriptor().getAnnotation()
                .annotationType().getSimpleName();
        return new FieldErrorDetail(
                violation.getPropertyPath().toString(),
                translateConstraintCode(annotation).name(),
                violation.getMessage());
    }

    private static FieldErrorCode translateConstraintCode(String constraintCode) {
        if (constraintCode == null) {
            return FieldErrorCode.INVALID_VALUE;
        }
        return switch (constraintCode) {
            case "NotNull", "NotBlank", "NotEmpty" -> FieldErrorCode.REQUIRED;
            case "Size", "Min", "Max", "Length" -> FieldErrorCode.SIZE;
            case "Pattern", "Email", "ValidEmail" -> FieldErrorCode.PATTERN;
            default -> FieldErrorCode.INVALID_VALUE;
        };
    }

    private ResponseEntity<ErrorResponse> build(
            ErrorCode errorCode,
            List<ErrorDetail> details,
            List<FieldErrorDetail> fieldErrors,
            HttpServletRequest request) {
        ErrorResponse body = new ErrorResponse(
                errorCode.status(),
                errorCode.name(),
                errorCode.message(),
                details,
                fieldErrors,
                Instant.now(),
                request.getRequestURI());
        return ResponseEntity.status(errorCode.status()).body(body);
    }
}
