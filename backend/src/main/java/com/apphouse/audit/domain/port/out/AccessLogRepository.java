package com.apphouse.audit.domain.port.out;

import com.apphouse.audit.domain.model.AccessLogEntry;
import com.apphouse.audit.domain.model.AccessLogPage;
import com.apphouse.audit.domain.model.AccessLogQuery;
import java.util.Set;

/**
 * Puerto de persistencia y consulta de {@code access_log}.
 */
public interface AccessLogRepository {

    AccessLogEntry save(AccessLogEntry entry);

    AccessLogPage findVisible(
            AccessLogQuery query,
            Set<Long> visibleGroupIds,
            boolean includesRoot,
            int page,
            int size);
}
