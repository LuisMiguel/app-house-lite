package com.apphouse.mailfilters.domain.model;

/**
 * Contraseña de apertura de PDFs asociada a un filtro de correo. Es un valor de entrada de solo
 * escritura: su {@code toString} siempre redacta el contenido y solo {@link #reveal()} expone el
 * texto en claro para cifrarlo.
 */
public final class ProcessorPassword {

    public static final int MAX_LENGTH = 500;
    private static final String REDACTED = "REDACTED";

    private final String value;

    public ProcessorPassword(String value) {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("Processor password must not be empty");
        }
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "Processor password must not exceed " + MAX_LENGTH + " characters");
        }
        this.value = value;
    }

    public String reveal() {
        return value;
    }

    @Override
    public String toString() {
        return "ProcessorPassword[" + REDACTED + "]";
    }
}
