package com.apphouse.mailfilters.domain.port.out;

import com.apphouse.mailfilters.domain.model.MailFilterExecution;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionPage;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Puerto de persistencia de ejecuciones (parejas filtro-correo) de filtros de correo.
 */
public interface MailFilterExecutionRepository {

    Optional<MailFilterExecution> find(Long filterId, Long messageId);

    MailFilterExecution save(MailFilterExecution execution);

    int resetForReprocess(Long filterId, boolean all, Instant now);

    MailFilterExecutionPage findPage(
            Long filterId, MailFilterExecutionStatus status, int page, int size);

    Map<MailFilterExecutionStatus, Long> countByStatus(Long filterId);

    Optional<MailFilterExecutionStatus> findStatus(Long filterId, Long messageId);

    boolean existsByFilterId(Long filterId);
}
