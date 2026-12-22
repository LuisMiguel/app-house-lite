package com.apphouse.users.domain.model;

import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Usuario del sistema. Java puro: sin dependencias de framework.
 *
 * <p>El email se normaliza (trim y minúsculas) y se valida con un formato básico. Un usuario
 * pertenece como máximo a un grupo mediante {@code groupId}, nulo hasta su aprobación.</p>
 */
public record User(
        Long id,
        String email,
        String firstName,
        String lastName,
        UserStatus status,
        Long groupId,
        Instant createdAt,
        Instant approvedAt,
        Instant lastAccessAt,
        int version) {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public User {
        email = normalizeEmail(email);
        if (firstName == null || firstName.isBlank()) {
            throw new IllegalArgumentException("User first name must not be blank");
        }
        if (lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("User last name must not be blank");
        }
        if (status == null) {
            throw new IllegalArgumentException("User status must not be null");
        }
    }

    /**
     * Constructor compatible con la firma anterior sin versión: delega con {@code version = 0}.
     */
    public User(
            Long id,
            String email,
            String firstName,
            String lastName,
            UserStatus status,
            Long groupId,
            Instant createdAt,
            Instant approvedAt,
            Instant lastAccessAt) {
        this(id, email, firstName, lastName, status, groupId, createdAt, approvedAt,
                lastAccessAt, 0);
    }

    /**
     * Normaliza un email (trim y minúsculas) y valida un formato básico.
     *
     * @throws InvalidEmailException si el email es nulo, está vacío o no tiene formato válido
     */
    public static String normalizeEmail(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new InvalidEmailException("Email is required");
        }
        String normalized = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new InvalidEmailException("Email format is not valid");
        }
        return normalized;
    }
}
