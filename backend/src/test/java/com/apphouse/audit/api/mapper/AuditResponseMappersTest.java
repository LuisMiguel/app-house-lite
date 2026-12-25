package com.apphouse.audit.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.audit.api.dto.AccessLogPageResponse;
import com.apphouse.audit.api.dto.AccessLogResponse;
import com.apphouse.audit.api.dto.AuditLogPageResponse;
import com.apphouse.audit.api.dto.AuditLogResponse;
import com.apphouse.audit.domain.model.AccessLogEntry;
import com.apphouse.audit.domain.model.AccessLogPage;
import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditLogEntry;
import com.apphouse.audit.domain.model.AuditLogPage;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AuditResponseMappersTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    private final AccessLogResponseMapper accessMapper = new AccessLogResponseMapper();
    private final AuditLogResponseMapper auditMapper = new AuditLogResponseMapper();

    @Test
    void mapsAccessLogEntryAndPage() {
        AccessLogEntry entry = new AccessLogEntry(
                1L, 5L, "ada@gmail.com", AccessLogType.LOGIN_OK, NOW, "203.0.113.1", "UA");

        AccessLogResponse response = accessMapper.toResponse(entry);

        assertThat(response).isEqualTo(new AccessLogResponse(
                1L, 5L, "ada@gmail.com", "LOGIN_OK", NOW, "203.0.113.1", "UA"));

        AccessLogPageResponse page = accessMapper.toPageResponse(
                new AccessLogPage(List.of(entry), 1, 20, 21, 2));
        assertThat(page.content()).containsExactly(response);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.totalElements()).isEqualTo(21);
        assertThat(page.totalPages()).isEqualTo(2);
    }

    @Test
    void mapsAccessLogEntryWithNullType() {
        AccessLogEntry entry = new AccessLogEntry(
                1L, null, null, null, NOW, null, null);

        assertThat(accessMapper.toResponse(entry).type()).isNull();
    }

    @Test
    void mapsAuditLogEntryAndPage() {
        AuditLogEntry entry = new AuditLogEntry(
                2L, 4L, AuditActions.GROUP_UPDATED, AuditEntityTypes.GROUP, 7L, 3L,
                Map.of("name", "Old"), Map.of("name", "New"), NOW);

        AuditLogResponse response = auditMapper.toResponse(entry);

        assertThat(response).isEqualTo(new AuditLogResponse(
                2L, 4L, AuditActions.GROUP_UPDATED, AuditEntityTypes.GROUP, 7L, 3L,
                Map.of("name", "Old"), Map.of("name", "New"), NOW));

        AuditLogPageResponse page = auditMapper.toPageResponse(
                new AuditLogPage(List.of(entry), 0, 10, 1, 1));
        assertThat(page.content()).containsExactly(response);
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(10);
        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.totalPages()).isEqualTo(1);
    }
}
