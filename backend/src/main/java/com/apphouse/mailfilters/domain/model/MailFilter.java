package com.apphouse.mailfilters.domain.model;

import java.time.Instant;
import java.util.regex.Pattern;

/**
 * Filtro de correo con nombre propiedad de una cuenta. El grupo propietario es siempre el de la
 * cuenta y no se almacena; el nombre es único por cuenta entre filtros no eliminados y se crea
 * siempre inactivo. La contraseña de procesado se guarda solo cifrada y su {@code toString} la
 * redacta. Java puro.
 */
public record MailFilter(
        Long id,
        Long accountId,
        String name,
        String description,
        MailFilterCriteria criteria,
        String processorCode,
        String processorPasswordEncrypted,
        int periodicityMinutes,
        boolean active,
        boolean deleted,
        Instant createdAt,
        int version) {

    public static final int MAX_NAME_LENGTH = 120;
    public static final int MAX_DESCRIPTION_LENGTH = 500;
    public static final int MAX_PROCESSOR_CODE_LENGTH = 64;
    private static final Pattern PROCESSOR_CODE_PATTERN =
            Pattern.compile("^[A-Z][A-Z0-9_]{0,63}$");
    private static final String REDACTED = "REDACTED";

    public MailFilter {
        if (accountId == null) {
            throw new IllegalArgumentException("Mail filter accountId must not be null");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Mail filter name must not be blank");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Mail filter name must not exceed " + MAX_NAME_LENGTH + " characters");
        }
        if (description != null && description.isBlank()) {
            description = null;
        } else if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException(
                    "Mail filter description must not exceed "
                            + MAX_DESCRIPTION_LENGTH + " characters");
        }
        if (criteria == null) {
            throw new IllegalArgumentException("Mail filter criteria must not be null");
        }
        if (processorCode == null || processorCode.isBlank()) {
            throw new IllegalArgumentException("Mail filter processorCode must not be blank");
        }
        if (processorCode.length() > MAX_PROCESSOR_CODE_LENGTH
                || !PROCESSOR_CODE_PATTERN.matcher(processorCode).matches()) {
            throw new IllegalArgumentException(
                    "Mail filter processorCode must match ^[A-Z][A-Z0-9_]{0,63}$");
        }
        if (processorPasswordEncrypted != null && processorPasswordEncrypted.isBlank()) {
            throw new IllegalArgumentException(
                    "Mail filter processorPasswordEncrypted must not be blank");
        }
        if (periodicityMinutes < 1) {
            throw new IllegalArgumentException(
                    "Mail filter periodicityMinutes must be greater than or equal to 1");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("Mail filter createdAt must not be null");
        }
        if (version < 0) {
            throw new IllegalArgumentException(
                    "Mail filter version must be greater than or equal to 0");
        }
    }

    /**
     * Constructor compatible sin contraseña de procesado.
     */
    public MailFilter(
            Long id,
            Long accountId,
            String name,
            String description,
            MailFilterCriteria criteria,
            String processorCode,
            int periodicityMinutes,
            boolean active,
            boolean deleted,
            Instant createdAt,
            int version) {
        this(
                id, accountId, name, description, criteria, processorCode, null,
                periodicityMinutes, active, deleted, createdAt, version);
    }

    /**
     * Crea un filtro nuevo siempre inactivo, no eliminado y con versión 0.
     */
    public static MailFilter create(
            Long accountId,
            String name,
            String description,
            MailFilterCriteria criteria,
            String processorCode,
            int periodicityMinutes,
            Instant createdAt) {
        return create(
                accountId, name, description, criteria, processorCode, periodicityMinutes,
                createdAt, null);
    }

    /**
     * Crea un filtro nuevo con la contraseña de procesado ya cifrada (o nula).
     */
    public static MailFilter create(
            Long accountId,
            String name,
            String description,
            MailFilterCriteria criteria,
            String processorCode,
            int periodicityMinutes,
            Instant createdAt,
            String processorPasswordEncrypted) {
        return new MailFilter(
                null, accountId, name, description, criteria, processorCode,
                processorPasswordEncrypted, periodicityMinutes, false, false, createdAt, 0);
    }

    public boolean hasProcessorPassword() {
        return processorPasswordEncrypted != null;
    }

    /**
     * Modifica los datos editables del filtro conservando la contraseña cifrada actual, id, estado
     * activo, borrado lógico y fecha de creación. La versión resultante es la esperada por el
     * cliente para el bloqueo optimista.
     */
    public MailFilter withDetails(
            String newName,
            String newDescription,
            Long newAccountId,
            MailFilterCriteria newCriteria,
            String newProcessorCode,
            int newPeriodicityMinutes,
            int expectedVersion) {
        return withDetails(
                newName, newDescription, newAccountId, newCriteria, newProcessorCode,
                newPeriodicityMinutes, expectedVersion, processorPasswordEncrypted);
    }

    /**
     * Modifica los datos editables del filtro sustituyendo también la contraseña cifrada.
     */
    public MailFilter withDetails(
            String newName,
            String newDescription,
            Long newAccountId,
            MailFilterCriteria newCriteria,
            String newProcessorCode,
            int newPeriodicityMinutes,
            int expectedVersion,
            String newProcessorPasswordEncrypted) {
        return new MailFilter(
                id, newAccountId, newName, newDescription, newCriteria, newProcessorCode,
                newProcessorPasswordEncrypted, newPeriodicityMinutes, active, deleted, createdAt,
                expectedVersion);
    }

    public MailFilter activate() {
        return new MailFilter(
                id, accountId, name, description, criteria, processorCode,
                processorPasswordEncrypted, periodicityMinutes, true, deleted, createdAt, version);
    }

    public MailFilter deactivate() {
        return new MailFilter(
                id, accountId, name, description, criteria, processorCode,
                processorPasswordEncrypted, periodicityMinutes, false, deleted, createdAt, version);
    }

    public MailFilter markDeleted() {
        return new MailFilter(
                id, accountId, name, description, criteria, processorCode,
                processorPasswordEncrypted, periodicityMinutes, false, true, createdAt, version);
    }

    @Override
    public String toString() {
        return "MailFilter[id=" + id
                + ", accountId=" + accountId
                + ", name=" + name
                + ", description=" + description
                + ", criteria=" + criteria
                + ", processorCode=" + processorCode
                + ", processorPasswordEncrypted="
                + (processorPasswordEncrypted == null ? "null" : REDACTED)
                + ", periodicityMinutes=" + periodicityMinutes
                + ", active=" + active
                + ", deleted=" + deleted
                + ", createdAt=" + createdAt
                + ", version=" + version + "]";
    }
}
