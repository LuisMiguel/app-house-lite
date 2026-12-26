package com.apphouse.mailfilters.domain.model;

/**
 * Criterios sobre los adjuntos del correo: nombre de fichero y tipo MIME. Debe existir al menos uno
 * y solo admiten {@link MatchMode#EQUALS} o {@link MatchMode#CONTAINS}. El nombre no puede superar
 * 500 caracteres y el tipo MIME 255. Java puro.
 */
public record AttachmentCriteria(TextCriterion filename, TextCriterion mimeType) {

    public static final int MAX_FILENAME_LENGTH = 500;
    public static final int MAX_MIME_TYPE_LENGTH = 255;

    public AttachmentCriteria {
        if (filename == null && mimeType == null) {
            throw new InvalidFilterCriteriaException(
                    "At least one attachment criterion is required");
        }
        validateCriterion(filename, "filename", MAX_FILENAME_LENGTH);
        validateCriterion(mimeType, "mimeType", MAX_MIME_TYPE_LENGTH);
    }

    private static void validateCriterion(
            TextCriterion criterion, String field, int maxLength) {
        if (criterion == null) {
            return;
        }
        if (criterion.mode() == MatchMode.REGEX) {
            throw new InvalidFilterCriteriaException(
                    "Attachment " + field + " criterion does not support REGEX mode");
        }
        if (criterion.value().length() > maxLength) {
            throw new InvalidFilterCriteriaException(
                    "Attachment " + field + " criterion must not exceed "
                            + maxLength + " characters");
        }
    }
}
