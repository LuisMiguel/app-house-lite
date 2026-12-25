package com.apphouse.mailbox.domain.model;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

/**
 * Cuenta de correo de Gmail propiedad de un grupo. Java puro: sin dependencias de framework.
 *
 * <p>El email permanece nulo hasta conectar y es único entre cuentas sin distinguir mayúsculas.
 * El token de refresco se guarda ya cifrado (nunca en claro). Las transiciones de estado se
 * aplican mediante métodos explícitos.</p>
 */
public record MailAccount(
        Long id,
        String name,
        String email,
        Long groupId,
        MailAccountStatus status,
        String refreshTokenEncrypted,
        Instant connectedAt,
        Instant lastErrorAt,
        String lastErrorMessage,
        Instant createdAt,
        int version) {

    public static final int MAX_NAME_LENGTH = 120;
    public static final int MAX_EMAIL_LENGTH = 320;
    public static final int MAX_ERROR_MESSAGE_LENGTH = 500;

    public MailAccount {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Mail account name must not be blank");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Mail account name must not exceed " + MAX_NAME_LENGTH + " characters");
        }
        if (groupId == null) {
            throw new IllegalArgumentException("Mail account groupId must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("Mail account status must not be null");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("Mail account creation date must not be null");
        }
        if (version < 0) {
            throw new IllegalArgumentException("Mail account version must be greater than or equal to 0");
        }
        email = normalizeEmail(email);
        if (email != null && email.length() > MAX_EMAIL_LENGTH) {
            throw new IllegalArgumentException(
                    "Mail account email must not exceed " + MAX_EMAIL_LENGTH + " characters");
        }
        refreshTokenEncrypted = isBlank(refreshTokenEncrypted) ? null : refreshTokenEncrypted;
        if (isBlank(lastErrorMessage)) {
            lastErrorMessage = null;
        } else if (lastErrorMessage.length() > MAX_ERROR_MESSAGE_LENGTH) {
            throw new IllegalArgumentException(
                    "Mail account lastErrorMessage must not exceed "
                            + MAX_ERROR_MESSAGE_LENGTH + " characters");
        }
    }

    /**
     * Modificación manual de nombre y estado con la versión esperada. Permite pasar a
     * {@code DISABLED} desde cualquier estado y, desde {@code DISABLED}, solo a {@code CONNECTED}
     * si ya hay token o a {@code PENDING_AUTH} si no lo hay. Cualquier otra transición se rechaza.
     */
    public MailAccount withDetails(String newName, MailAccountStatus newStatus, int expectedVersion) {
        MailAccountStatus targetStatus = newStatus == null ? status : newStatus;
        if (targetStatus != status) {
            if (targetStatus == MailAccountStatus.DISABLED) {
                // Permitido desde cualquier estado distinto de DISABLED.
            } else if (status == MailAccountStatus.DISABLED) {
                if (targetStatus == MailAccountStatus.CONNECTED && hasRefreshToken()) {
                    // Rehabilitación a CONNECTED con el token existente.
                } else if (targetStatus == MailAccountStatus.PENDING_AUTH && !hasRefreshToken()) {
                    // Vuelta a PENDING_AUTH solo sin token.
                } else {
                    throw new MailAccountInvalidStateException(
                            "Manual transition from DISABLED to " + targetStatus
                                    + " is not allowed for this account");
                }
            } else {
                throw new MailAccountInvalidStateException(
                        "Manual transition from " + status + " to " + targetStatus
                                + " is not allowed");
            }
        }
        return new MailAccount(
                id,
                newName,
                email,
                groupId,
                targetStatus,
                refreshTokenEncrypted,
                connectedAt,
                lastErrorAt,
                lastErrorMessage,
                createdAt,
                expectedVersion);
    }

    /**
     * Marca la cuenta como conectada tras un flujo OAuth2 correcto: sustituye el token cifrado y
     * la fecha de conexión, limpia el último error y exige que el email coincida si ya existía.
     */
    public MailAccount markConnected(String newEmail, String encryptedToken, Instant now) {
        if (status == MailAccountStatus.DISABLED) {
            throw new MailAccountInvalidStateException("A DISABLED mail account cannot be connected");
        }
        if (now == null) {
            throw new IllegalArgumentException("Connection date must not be null");
        }
        if (isBlank(newEmail)) {
            throw new IllegalArgumentException("Connected email must not be blank");
        }
        if (isBlank(encryptedToken)) {
            throw new IllegalArgumentException("Encrypted refresh token must not be blank");
        }
        String normalizedEmail = normalizeEmail(newEmail);
        if (email != null && !email.equalsIgnoreCase(normalizedEmail)) {
            throw new MailAccountEmailMismatchException(
                    "Mail account email does not match the reconnected mailbox");
        }
        return new MailAccount(
                id,
                name,
                normalizedEmail,
                groupId,
                MailAccountStatus.CONNECTED,
                encryptedToken,
                now,
                null,
                null,
                createdAt,
                version);
    }

    /**
     * Pasa la cuenta a {@code ERROR} conservando email, token y fecha de conexión, y registra la
     * fecha y el código de motivo. Una cuenta {@code DISABLED} no cambia.
     */
    public MailAccount markError(String reason, Instant now) {
        if (status == MailAccountStatus.DISABLED) {
            throw new MailAccountInvalidStateException("A DISABLED mail account cannot change to ERROR");
        }
        validateReason(reason, now);
        return new MailAccount(
                id,
                name,
                email,
                groupId,
                MailAccountStatus.ERROR,
                refreshTokenEncrypted,
                connectedAt,
                now,
                reason,
                createdAt,
                version);
    }

    /**
     * Registra solo la fecha y el código de motivo del último error sin modificar estado, email,
     * token ni fecha de conexión (RSK-136).
     */
    public MailAccount recordError(String reason, Instant now) {
        validateReason(reason, now);
        return new MailAccount(
                id,
                name,
                email,
                groupId,
                status,
                refreshTokenEncrypted,
                connectedAt,
                now,
                reason,
                createdAt,
                version);
    }

    public boolean hasRefreshToken() {
        return !isBlank(refreshTokenEncrypted);
    }

    private static void validateReason(String reason, Instant now) {
        if (Objects.isNull(reason) || reason.isBlank()) {
            throw new IllegalArgumentException("Error reason must not be blank");
        }
        if (now == null) {
            throw new IllegalArgumentException("Error date must not be null");
        }
    }

    private static String normalizeEmail(String rawEmail) {
        if (rawEmail == null) {
            return null;
        }
        String trimmed = rawEmail.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
