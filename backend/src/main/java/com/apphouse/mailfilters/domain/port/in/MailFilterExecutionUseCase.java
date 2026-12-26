package com.apphouse.mailfilters.domain.port.in;

import com.apphouse.mailfilters.domain.model.MailFilterExecutionPage;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunPage;
import com.apphouse.mailfilters.domain.model.MailFilterSummary;

/**
 * Casos de uso de ejecución manual, reproceso y consulta de ejecuciones/histórico de filtros.
 */
public interface MailFilterExecutionUseCase {

    MailFilterRun startManualRun(String actorEmail, Long filterId);

    MailFilterRun reprocess(String actorEmail, Long filterId, boolean all);

    MailFilterRun reprocessMessage(String actorEmail, Long filterId, Long messageId);

    MailFilterExecutionPage listExecutions(
            String actorEmail,
            Long filterId,
            MailFilterExecutionStatus status,
            int page,
            int size);

    MailFilterRunPage listRuns(String actorEmail, Long filterId, int page, int size);

    MailFilterSummary summary(String actorEmail, Long filterId);
}
