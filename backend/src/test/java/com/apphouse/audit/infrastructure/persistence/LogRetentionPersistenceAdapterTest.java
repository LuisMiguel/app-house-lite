package com.apphouse.audit.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apphouse.audit.domain.model.PurgeResult;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class LogRetentionPersistenceAdapterTest {

    private final AccessLogSpringDataRepository accessRepository =
            mock(AccessLogSpringDataRepository.class);
    private final AuditLogSpringDataRepository auditRepository =
            mock(AuditLogSpringDataRepository.class);
    private final LogRetentionPersistenceAdapter adapter =
            new LogRetentionPersistenceAdapter(accessRepository, auditRepository);

    @Test
    void deletesBothTablesInFixedOrderForCutoff() {
        Instant cutoff = Instant.parse("2025-12-25T10:00:00Z");
        when(accessRepository.deleteOlderThan(cutoff)).thenReturn(4);
        when(auditRepository.deleteOlderThan(cutoff)).thenReturn(2);

        PurgeResult result = adapter.purgeBefore(cutoff);

        assertThat(result).isEqualTo(new PurgeResult(4, 2));
        InOrder order = inOrder(accessRepository, auditRepository);
        order.verify(accessRepository).deleteOlderThan(cutoff);
        order.verify(auditRepository).deleteOlderThan(cutoff);
        verify(accessRepository).deleteOlderThan(cutoff);
    }
}
