package com.apphouse.mailfilters.domain.model;

/**
 * Los criterios del filtro no cumplen las reglas de combinación, modos o longitudes permitidas.
 */
public class InvalidFilterCriteriaException extends RuntimeException {

    public InvalidFilterCriteriaException(String message) {
        super(message);
    }
}
