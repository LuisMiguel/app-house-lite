package com.apphouse.mailfilters.domain.model;

/**
 * Comando inmutable para crear un filtro de correo en una cuenta. El filtro se crea siempre
 * inactivo; {@code description} es opcional y el cambio de contraseña solo admite conservar
 * (sin contraseña) o sustituir.
 */
public record CreateMailFilterCommand(
        String name,
        String description,
        Long accountId,
        MailFilterCriteria criteria,
        String processorCode,
        int periodicityMinutes,
        ProcessorPasswordChange processorPasswordChange) {

    public CreateMailFilterCommand {
        if (processorPasswordChange == null) {
            throw new IllegalArgumentException(
                    "Create mail filter processorPasswordChange must not be null");
        }
        if (processorPasswordChange == ProcessorPasswordChange.CLEAR
                || processorPasswordChange instanceof ProcessorPasswordChange.Clear) {
            throw new IllegalArgumentException(
                    "Create mail filter processorPasswordChange cannot be CLEAR");
        }
    }

    /**
     * Constructor compatible que conserva la ausencia de contraseña.
     */
    public CreateMailFilterCommand(
            String name,
            String description,
            Long accountId,
            MailFilterCriteria criteria,
            String processorCode,
            int periodicityMinutes) {
        this(
                name, description, accountId, criteria, processorCode, periodicityMinutes,
                ProcessorPasswordChange.KEEP);
    }
}
