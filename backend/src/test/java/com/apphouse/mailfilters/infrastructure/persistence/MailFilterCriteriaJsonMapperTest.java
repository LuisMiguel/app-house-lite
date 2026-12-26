package com.apphouse.mailfilters.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.mailfilters.domain.model.AttachmentCriteria;
import com.apphouse.mailfilters.domain.model.InvalidFilterCriteriaException;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MailFilterCriteriaJsonMapperTest {

    private static final Instant RECEIVED_FROM = Instant.parse("2026-01-01T00:00:00Z");
    private final MailFilterCriteriaJsonMapper mapper = new MailFilterCriteriaJsonMapper();

    @Test
    void mapsFullCriteriaToExpectedJsonShapeAndRoundTrips() {
        MailFilterCriteria criteria = new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "@iberdrola.es"),
                new TextCriterion(MatchMode.REGEX, "^Factura"),
                true,
                new AttachmentCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "factura"),
                        new TextCriterion(MatchMode.EQUALS, "application/pdf")),
                RECEIVED_FROM);

        Map<String, Object> map = mapper.toMap(criteria);

        assertThat(map).containsOnlyKeys(
                "sender", "subject", "hasAttachment", "attachment", "receivedFrom");
        assertThat(map.get("sender")).isEqualTo(
                Map.of("mode", "CONTAINS", "value", "@iberdrola.es"));
        assertThat(map.get("subject")).isEqualTo(
                Map.of("mode", "REGEX", "value", "^Factura"));
        assertThat(map.get("hasAttachment")).isEqualTo(true);
        assertThat(map.get("attachment")).isEqualTo(Map.of(
                "filename", Map.of("mode", "CONTAINS", "value", "factura"),
                "mimeType", Map.of("mode", "EQUALS", "value", "application/pdf")));
        assertThat(map.get("receivedFrom")).isEqualTo("2026-01-01T00:00:00Z");
        assertThat(mapper.toCriteria(map)).isEqualTo(criteria);
    }

    @Test
    void mapsMinimalCriteriaAndOneAttachmentSide() {
        MailFilterCriteria receivedOnly = new MailFilterCriteria(
                null, null, null, null, RECEIVED_FROM);
        assertThat(mapper.toMap(receivedOnly)).containsOnlyKeys("receivedFrom");
        assertThat(mapper.toCriteria(mapper.toMap(receivedOnly))).isEqualTo(receivedOnly);

        MailFilterCriteria filenameOnly = new MailFilterCriteria(
                null, null, null,
                new AttachmentCriteria(
                        new TextCriterion(MatchMode.EQUALS, "factura.pdf"), null),
                null);
        Map<String, Object> map = mapper.toMap(filenameOnly);
        assertThat(((Map<?, ?>) map.get("attachment")).keySet())
                .isEqualTo(java.util.Set.of("filename"));
        assertThat(mapper.toCriteria(map)).isEqualTo(filenameOnly);

        MailFilterCriteria mimeOnly = new MailFilterCriteria(
                null, null, false, null, null);
        assertThat(mapper.toCriteria(mapper.toMap(mimeOnly))).isEqualTo(mimeOnly);
    }

    @Test
    void rejectsNullAndInvalidStructures() {
        assertThatThrownBy(() -> mapper.toMap(null))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(null))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of()))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("unknown", "value")))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("sender", "not-a-map")))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("sender", Map.of())))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("sender",
                Map.of("mode", "EQUALS", "value", "a", "extra", "b"))))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("sender",
                Map.of("mode", "EQUALS"))))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("sender",
                Map.of("mode", "NOPE", "value", "a"))))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("sender",
                Map.of("mode", "REGEX", "value", "a"))))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("sender",
                Map.of("mode", "EQUALS", "value", "   "))))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("subject",
                Map.of("mode", "EQUALS", "value", "a".repeat(1001)))))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("hasAttachment", "true")))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("attachment", "not-a-map")))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("attachment", Map.of())))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("attachment",
                Map.of("filename", Map.of("mode", "CONTAINS", "value", "a"),
                        "extra", "b"))))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("attachment",
                Map.of("filename", Map.of("mode", "REGEX", "value", "a")))))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("receivedFrom", 123)))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of("receivedFrom", "not-a-date")))
                .isInstanceOf(InvalidFilterCriteriaException.class);
        assertThatThrownBy(() -> mapper.toCriteria(Map.of(
                "hasAttachment", false,
                "attachment", Map.of(
                        "filename", Map.of("mode", "CONTAINS", "value", "a")))))
                .isInstanceOf(InvalidFilterCriteriaException.class);
    }

    @Test
    void acceptsMutableMapsAndRejectsNonStringKeys() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("subject", new HashMap<>(Map.of("mode", "CONTAINS", "value", "factura")));
        assertThat(mapper.toCriteria(map).subject().value()).isEqualTo("factura");

        Map<Object, Object> nonStringKey = new HashMap<>();
        nonStringKey.put(1, "value");
        @SuppressWarnings("unchecked")
        Map<String, Object> raw = (Map<String, Object>) (Map<?, ?>) nonStringKey;
        assertThatThrownBy(() -> mapper.toCriteria(
                Map.of("attachment", raw)))
                .isInstanceOf(InvalidFilterCriteriaException.class);
    }
}
