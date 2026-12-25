package com.apphouse.audit.domain.port.out;

import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.model.AuditLogEntry;
import com.apphouse.audit.domain.model.AuditLogPage;
import com.apphouse.audit.domain.model.AuditLogQuery;
import java.util.Set;

/**
 * Puerto de persistencia de {@code audit_log}.
 */
public interface AuditLogRepository {

    AuditLogEntry save(AuditEvent event);

    AuditLogPage findVisible(
            AuditLogQuery query,
            Set<Long> visibleGroupIds,
            boolean includesRoot,
            int page,
            int size);
}
