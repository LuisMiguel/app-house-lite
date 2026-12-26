package com.apphouse.mailfilters.domain.model;

/**
 * El código de procesador solicitado no existe en el catálogo de procesadores registrados.
 */
public class ProcessorNotFoundException extends RuntimeException {

    public ProcessorNotFoundException(String message) {
        super(message);
    }
}
