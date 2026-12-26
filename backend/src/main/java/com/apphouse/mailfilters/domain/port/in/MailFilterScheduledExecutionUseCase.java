package com.apphouse.mailfilters.domain.port.in;

/**
 * Caso de uso invocado periódicamente para lanzar la ejecución de los filtros activos vencidos.
 */
public interface MailFilterScheduledExecutionUseCase {

    /**
     * Evalúa los filtros activos y lanza los que correspondan; devuelve cuántos runs se lanzaron.
     */
    int runDueFilters();
}
