package com.apphouse.users.domain.model;

import java.time.Instant;
import java.util.Locale;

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

    public User {
        email = normalizeEmail(email);
        boolean firstNameBlank = firstName == null || firstName.isBlank();
        boolean lastNameBlank = lastName == null || lastName.isBlank();
        if (firstNameBlank && lastNameBlank) {
            // Se admite el par completo vacío (usuarios heredados y administrador inicial).
            firstName = "";
            lastName = "";
        } else {
            if (firstNameBlank) {
                throw new IllegalArgumentException("User first name must not be blank");
            }
            if (lastNameBlank) {
                throw new IllegalArgumentException("User last name must not be blank");
            }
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
     * Devuelve una copia con nombre y apellidos actualizados y la versión esperada recibida,
     * conservando email, estado, grupo, fechas y última versión aplicada. Valida los campos mediante
     * el constructor canónico.
     */
    public User withDetails(String newFirstName, String newLastName, int expectedVersion) {
        return new User(
                id,
                email,
                newFirstName,
                newLastName,
                status,
                groupId,
                createdAt,
                approvedAt,
                lastAccessAt,
                expectedVersion);
    }

    /**
     * Cambia el grupo del usuario con la versión esperada recibida. Solo se permite en estado
     * {@code APPROVED} o {@code DISABLED}; en otro estado lanza
     * {@link InvalidStateTransitionException}.
     */
    public User changeGroup(Long newGroupId, int expectedVersion) {
        if (newGroupId == null) {
            throw new IllegalArgumentException("Group is required");
        }
        if (status != UserStatus.APPROVED && status != UserStatus.DISABLED) {
            throw new InvalidStateTransitionException(
                    "Group can only change for APPROVED or DISABLED users");
        }
        return new User(
                id,
                email,
                firstName,
                lastName,
                status,
                newGroupId,
                createdAt,
                approvedAt,
                lastAccessAt,
                expectedVersion);
    }

    /**
     * Aprueba un usuario {@code PENDING} asignándole grupo y fecha de aprobación.
     */
    public User approve(Long newGroupId, Instant approvedAt) {
        if (status != UserStatus.PENDING) {
            throw new InvalidStateTransitionException("Only PENDING users can be approved");
        }
        if (newGroupId == null) {
            throw new IllegalArgumentException("Group is required");
        }
        if (approvedAt == null) {
            throw new IllegalArgumentException("Approval date is required");
        }
        return new User(
                id,
                email,
                firstName,
                lastName,
                UserStatus.APPROVED,
                newGroupId,
                createdAt,
                approvedAt,
                lastAccessAt,
                version);
    }

    /**
     * Rechaza un usuario {@code PENDING} dejándolo sin grupo ni fecha de aprobación.
     */
    public User reject() {
        if (status != UserStatus.PENDING) {
            throw new InvalidStateTransitionException("Only PENDING users can be rejected");
        }
        return new User(
                id,
                email,
                firstName,
                lastName,
                UserStatus.REJECTED,
                null,
                createdAt,
                null,
                lastAccessAt,
                version);
    }

    /**
     * Reabre un usuario {@code REJECTED} devolviéndolo a {@code PENDING} sin grupo ni fecha de
     * aprobación.
     */
    public User reopen() {
        if (status != UserStatus.REJECTED) {
            throw new InvalidStateTransitionException("Only REJECTED users can be reopened");
        }
        return new User(
                id,
                email,
                firstName,
                lastName,
                UserStatus.PENDING,
                null,
                createdAt,
                null,
                lastAccessAt,
                version);
    }

    /**
     * Deshabilita un usuario {@code APPROVED} conservando grupo, aprobación y última versión.
     */
    public User disable() {
        if (status != UserStatus.APPROVED) {
            throw new InvalidStateTransitionException("Only APPROVED users can be disabled");
        }
        return new User(
                id,
                email,
                firstName,
                lastName,
                UserStatus.DISABLED,
                groupId,
                createdAt,
                approvedAt,
                lastAccessAt,
                version);
    }

    /**
     * Rehabilita un usuario {@code DISABLED} conservando grupo, aprobación y última versión.
     */
    public User enable() {
        if (status != UserStatus.DISABLED) {
            throw new InvalidStateTransitionException("Only DISABLED users can be enabled");
        }
        return new User(
                id,
                email,
                firstName,
                lastName,
                UserStatus.APPROVED,
                groupId,
                createdAt,
                approvedAt,
                lastAccessAt,
                version);
    }

    /**
     * Completa nombre y apellidos si el par actual está vacío, recortando los recibidos; si ya
     * estaban informados devuelve el usuario actual sin sobrescribirlos. Conserva el resto de
     * campos y la versión actual.
     */
    public User withNamesIfMissing(String newFirstName, String newLastName) {
        boolean namesMissing = isBlank(firstName) && isBlank(lastName);
        if (!namesMissing) {
            return this;
        }
        if (isBlank(newFirstName) || isBlank(newLastName)) {
            throw new IllegalArgumentException(
                    "First name and last name are required to complete missing names");
        }
        return new User(
                id,
                email,
                newFirstName.trim(),
                newLastName.trim(),
                status,
                groupId,
                createdAt,
                approvedAt,
                lastAccessAt,
                version);
    }

    /**
     * Actualiza la fecha de último acceso conservando el resto de campos y la versión actual.
     */
    public User withLastAccess(Instant lastAccessAt) {
        if (lastAccessAt == null) {
            throw new IllegalArgumentException("Last access date is required");
        }
        return new User(
                id,
                email,
                firstName,
                lastName,
                status,
                groupId,
                createdAt,
                approvedAt,
                lastAccessAt,
                version);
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
        if (!isValidEmail(normalized)) {
            throw new InvalidEmailException("Email format is not valid");
        }
        return normalized;
    }

    /**
     * Validación lineal equivalente a {@code ^[^@\s]+@[^@\s]+\.[^@\s]+$}: exactamente un
     * {@code @} que no es primer ni último carácter, sin espacios ASCII de regex y con al menos
     * un punto rodeado de caracteres en el dominio.
     */
    private static boolean isValidEmail(String value) {
        int atIndex = -1;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (isRegexWhitespace(c)) {
                return false;
            }
            if (c == '@') {
                if (atIndex != -1) {
                    return false;
                }
                atIndex = i;
            }
        }
        if (atIndex <= 0 || atIndex == value.length() - 1) {
            return false;
        }
        return hasSurroundedDot(value, atIndex + 1, value.length());
    }

    private static boolean hasSurroundedDot(String value, int start, int end) {
        if (end - start < 3) {
            return false;
        }
        for (int i = start + 1; i < end - 1; i++) {
            if (value.charAt(i) == '.') {
                return true;
            }
        }
        return false;
    }

    private static boolean isRegexWhitespace(char c) {
        return c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\f' || c == '\r';
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
