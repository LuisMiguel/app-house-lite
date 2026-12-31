package com.apphouse.mailfilters.domain.processor;

/**
 * Contraseña de apertura de PDFs descifrada para un run de filtro. Expone su estado
 * ({@code ABSENT}, {@code UNAVAILABLE} o {@code PRESENT}) sin revelar el contenido salvo mediante
 * {@link #reveal()} y con {@code toString} siempre redactado. Java puro.
 */
public final class ProcessorPassword {

    public enum State {
        ABSENT,
        UNAVAILABLE,
        PRESENT
    }

    private static final String REDACTED = "REDACTED";
    private static final ProcessorPassword ABSENT = new ProcessorPassword(State.ABSENT, null);
    private static final ProcessorPassword UNAVAILABLE =
            new ProcessorPassword(State.UNAVAILABLE, null);

    private final State state;
    private final String value;

    private ProcessorPassword(State state, String value) {
        this.state = state;
        this.value = value;
    }

    public static ProcessorPassword absent() {
        return ABSENT;
    }

    public static ProcessorPassword unavailable() {
        return UNAVAILABLE;
    }

    public static ProcessorPassword present(String value) {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("Present processor password must not be empty");
        }
        return new ProcessorPassword(State.PRESENT, value);
    }

    public State state() {
        return state;
    }

    public boolean isPresent() {
        return state == State.PRESENT;
    }

    /**
     * Devuelve el texto en claro solo cuando el estado es {@code PRESENT}.
     */
    public String reveal() {
        if (state != State.PRESENT) {
            throw new IllegalStateException(
                    "Processor password is not available for state " + state);
        }
        return value;
    }

    @Override
    public String toString() {
        return "ProcessorPassword[state=" + state + ", value="
                + (state == State.PRESENT ? REDACTED : "null") + "]";
    }
}
