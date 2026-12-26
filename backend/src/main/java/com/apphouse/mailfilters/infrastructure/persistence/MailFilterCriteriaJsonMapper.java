package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.AttachmentCriteria;
import com.apphouse.mailfilters.domain.model.InvalidFilterCriteriaException;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Mapeo explícito y validado entre {@link MailFilterCriteria} y el mapa JSONB persistido en
 * {@code mail_filter.criteria}. Cualquier clave desconocida, tipo incorrecto o estructura inválida
 * se rechaza con {@link InvalidFilterCriteriaException} (RSK-146).
 */
public class MailFilterCriteriaJsonMapper {

    private static final Set<String> CRITERIA_FIELDS =
            Set.of("sender", "subject", "hasAttachment", "attachment", "receivedFrom");
    private static final Set<String> CRITERION_FIELDS = Set.of("mode", "value");
    private static final Set<String> ATTACHMENT_FIELDS = Set.of("filename", "mimeType");

    public Map<String, Object> toMap(MailFilterCriteria criteria) {
        if (criteria == null) {
            throw new InvalidFilterCriteriaException("Mail filter criteria must not be null");
        }
        Map<String, Object> map = new LinkedHashMap<>();
        if (criteria.sender() != null) {
            map.put("sender", toCriterionMap(criteria.sender()));
        }
        if (criteria.subject() != null) {
            map.put("subject", toCriterionMap(criteria.subject()));
        }
        if (criteria.hasAttachment() != null) {
            map.put("hasAttachment", criteria.hasAttachment());
        }
        if (criteria.attachment() != null) {
            Map<String, Object> attachment = new LinkedHashMap<>();
            if (criteria.attachment().filename() != null) {
                attachment.put("filename", toCriterionMap(criteria.attachment().filename()));
            }
            if (criteria.attachment().mimeType() != null) {
                attachment.put("mimeType", toCriterionMap(criteria.attachment().mimeType()));
            }
            map.put("attachment", attachment);
        }
        if (criteria.receivedFrom() != null) {
            map.put("receivedFrom", criteria.receivedFrom().toString());
        }
        return map;
    }

    public MailFilterCriteria toCriteria(Map<String, Object> raw) {
        if (raw == null) {
            throw new InvalidFilterCriteriaException("Mail filter criteria map must not be null");
        }
        validateKeys(raw, CRITERIA_FIELDS, "criteria");
        TextCriterion sender = raw.get("sender") == null
                ? null
                : toCriterion(raw.get("sender"), "sender");
        TextCriterion subject = raw.get("subject") == null
                ? null
                : toCriterion(raw.get("subject"), "subject");
        Boolean hasAttachment = raw.get("hasAttachment") == null
                ? null
                : toBoolean(raw.get("hasAttachment"), "hasAttachment");
        AttachmentCriteria attachment = raw.get("attachment") == null
                ? null
                : toAttachment(raw.get("attachment"));
        Instant receivedFrom = raw.get("receivedFrom") == null
                ? null
                : toInstant(raw.get("receivedFrom"));
        return new MailFilterCriteria(sender, subject, hasAttachment, attachment, receivedFrom);
    }

    private static Map<String, Object> toCriterionMap(TextCriterion criterion) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("mode", criterion.mode().name());
        map.put("value", criterion.value());
        return map;
    }

    private static AttachmentCriteria toAttachment(Object rawAttachment) {
        Map<String, Object> map = asMap(rawAttachment, "attachment");
        validateKeys(map, ATTACHMENT_FIELDS, "attachment");
        TextCriterion filename = map.get("filename") == null
                ? null
                : toCriterion(map.get("filename"), "attachment.filename");
        TextCriterion mimeType = map.get("mimeType") == null
                ? null
                : toCriterion(map.get("mimeType"), "attachment.mimeType");
        return new AttachmentCriteria(filename, mimeType);
    }

    private static TextCriterion toCriterion(Object rawCriterion, String field) {
        Map<String, Object> map = asMap(rawCriterion, field);
        validateKeys(map, CRITERION_FIELDS, field);
        Object rawMode = map.get("mode");
        Object rawValue = map.get("value");
        if (!(rawMode instanceof String modeName) || !(rawValue instanceof String value)) {
            throw new InvalidFilterCriteriaException(
                    "Criterion " + field + " requires string mode and value");
        }
        MatchMode mode;
        try {
            mode = MatchMode.valueOf(modeName);
        } catch (IllegalArgumentException ex) {
            throw new InvalidFilterCriteriaException(
                    "Unknown match mode for criterion " + field);
        }
        return new TextCriterion(mode, value);
    }

    private static boolean toBoolean(Object rawBoolean, String field) {
        if (rawBoolean instanceof Boolean value) {
            return value;
        }
        throw new InvalidFilterCriteriaException(field + " must be a boolean");
    }

    private static Instant toInstant(Object rawInstant) {
        if (!(rawInstant instanceof String value)) {
            throw new InvalidFilterCriteriaException(
                    "receivedFrom must be an ISO-8601 instant string");
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ex) {
            throw new InvalidFilterCriteriaException(
                    "receivedFrom must be an ISO-8601 instant string");
        }
    }

    private static Map<String, Object> asMap(Object raw, String field) {
        if (!(raw instanceof Map<?, ?> rawMap)) {
            throw new InvalidFilterCriteriaException(field + " must be an object");
        }
        Map<String, Object> map = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                throw new InvalidFilterCriteriaException(field + " keys must be strings");
            }
            map.put(key, entry.getValue());
        }
        return map;
    }

    private static void validateKeys(
            Map<String, Object> map, Set<String> allowed, String field) {
        for (String key : map.keySet()) {
            if (!allowed.contains(key)) {
                throw new InvalidFilterCriteriaException(
                        "Unsupported field in " + field + ": " + key);
            }
        }
    }
}
