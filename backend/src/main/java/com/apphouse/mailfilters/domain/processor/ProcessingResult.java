package com.apphouse.mailfilters.domain.processor;

import java.util.Objects;

/**
 * Resultado del procesado de un correo por un {@link MailProcessor}. Un fallo exige un motivo no
 * vacío de hasta 500 caracteres que no puede contener contenido del correo; un éxito no lleva
 * motivo. Java puro.
 */
public final class ProcessingResult {

    public static final int MAX_REASON_LENGTH = 500;

    private final boolean success;
    private final String reason;

    public ProcessingResult(boolean success, String reason) {
        if (success) {
            if (reason != null) {
                throw new IllegalArgumentException(
                        "Successful processing result must not include a reason");
            }
        } else {
            if (reason == null || reason.isBlank()) {
                throw new IllegalArgumentException(
                        "Failed processing result requires a non-blank reason");
            }
            if (reason.length() > MAX_REASON_LENGTH) {
                throw new IllegalArgumentException(
                        "Failed processing result reason must not exceed "
                                + MAX_REASON_LENGTH + " characters");
            }
        }
        this.success = success;
        this.reason = reason;
    }

    public static ProcessingResult success() {
        return new ProcessingResult(true, null);
    }

    public static ProcessingResult failure(String reason) {
        return new ProcessingResult(false, reason);
    }

    public boolean isSuccess() {
        return success;
    }

    public String reason() {
        return reason;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ProcessingResult that)) {
            return false;
        }
        return success == that.success && Objects.equals(reason, that.reason);
    }

    @Override
    public int hashCode() {
        return Objects.hash(success, reason);
    }

    @Override
    public String toString() {
        return "ProcessingResult[success=" + success + ", reason=" + reason + "]";
    }
}
