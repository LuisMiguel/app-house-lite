package com.apphouse.mailfilters.domain.model;

/**
 * Criterio de texto de un filtro de correo. El valor no puede estar vacío y tiene un máximo de
 * 1000 caracteres; los modos permitidos y los límites adicionales de cada campo se validan en
 * {@link MailFilterCriteria} y {@link AttachmentCriteria}. Java puro.
 */
public record TextCriterion(MatchMode mode, String value) {

    public static final int MAX_VALUE_LENGTH = 1000;

    public TextCriterion {
        if (mode == null) {
            throw new InvalidFilterCriteriaException("Text criterion mode must not be null");
        }
        if (value == null || value.isBlank()) {
            throw new InvalidFilterCriteriaException("Text criterion value must not be blank");
        }
        if (value.length() > MAX_VALUE_LENGTH) {
            throw new InvalidFilterCriteriaException(
                    "Text criterion value must not exceed " + MAX_VALUE_LENGTH + " characters");
        }
    }
}
