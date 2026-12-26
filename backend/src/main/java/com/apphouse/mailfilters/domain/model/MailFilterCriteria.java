package com.apphouse.mailfilters.domain.model;

import java.time.Instant;

/**
 * Criterios combinados con AND de un filtro de correo. Todos son opcionales pero debe existir al
 * menos uno; {@code hasAttachment=false} cuenta como criterio y es incompatible con criterios de
 * adjunto. El remitente solo admite {@link MatchMode#EQUALS} o {@link MatchMode#CONTAINS}; el
 * asunto admite también {@link MatchMode#REGEX}. Java puro.
 */
public record MailFilterCriteria(
        TextCriterion sender,
        TextCriterion subject,
        Boolean hasAttachment,
        AttachmentCriteria attachment,
        Instant receivedFrom) {

    public static final int MAX_SENDER_LENGTH = 1000;
    public static final int MAX_SUBJECT_LENGTH = 1000;

    public MailFilterCriteria {
        if (sender == null && subject == null && hasAttachment == null
                && attachment == null && receivedFrom == null) {
            throw new InvalidFilterCriteriaException("At least one mail filter criterion is required");
        }
        if (sender != null) {
            if (sender.mode() == MatchMode.REGEX) {
                throw new InvalidFilterCriteriaException(
                        "Sender criterion does not support REGEX mode");
            }
            if (sender.value().length() > MAX_SENDER_LENGTH) {
                throw new InvalidFilterCriteriaException(
                        "Sender criterion must not exceed " + MAX_SENDER_LENGTH + " characters");
            }
        }
        if (subject != null && subject.value().length() > MAX_SUBJECT_LENGTH) {
            throw new InvalidFilterCriteriaException(
                    "Subject criterion must not exceed " + MAX_SUBJECT_LENGTH + " characters");
        }
        if (attachment != null && Boolean.FALSE.equals(hasAttachment)) {
            throw new InvalidFilterCriteriaException(
                    "Attachment criteria cannot be combined with hasAttachment=false");
        }
    }
}
