package com.apphouse.mailfilters.domain.model;

/**
 * Comando inmutable para modificar los datos editables de un filtro de correo con la versión
 * esperada por el cliente. No altera el estado activo ni el borrado lógico. El cambio de
 * contraseña puede conservarla, eliminarla o sustituirla.
 */
public record UpdateMailFilterCommand(
        String name,
        String description,
        Long accountId,
        MailFilterCriteria criteria,
        String processorCode,
        int periodicityMinutes,
        ProcessorPasswordChange processorPasswordChange,
        int version) {

    public UpdateMailFilterCommand {
        if (processorPasswordChange == null) {
            throw new IllegalArgumentException(
                    "Update mail filter processorPasswordChange must not be null");
        }
    }

    /**
     * Constructor compatible que conserva la contraseña actual.
     */
    public UpdateMailFilterCommand(
            String name,
            String description,
            Long accountId,
            MailFilterCriteria criteria,
            String processorCode,
            int periodicityMinutes,
            int version) {
        this(
                name, description, accountId, criteria, processorCode, periodicityMinutes,
                ProcessorPasswordChange.KEEP, version);
    }
}
