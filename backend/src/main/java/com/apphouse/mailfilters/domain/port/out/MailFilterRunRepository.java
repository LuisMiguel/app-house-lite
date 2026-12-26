package com.apphouse.mailfilters.domain.port.out;

import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunPage;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Puerto de persistencia de runs de ejecución de filtros de correo.
 */
public interface MailFilterRunRepository {

    MailFilterRun startRun(MailFilterRun run);

    MailFilterRun finishRun(MailFilterRun run);

    Optional<MailFilterRun> findById(Long id);

    List<MailFilterRun> findUnfinishedByFilterId(Long filterId);

    Optional<Instant> findLatestStartedAt(Long filterId);

    MailFilterRunPage findRuns(Long filterId, int page, int size);

    boolean existsUnfinishedByFilterId(Long filterId);

    boolean existsByFilterId(Long filterId);
}
