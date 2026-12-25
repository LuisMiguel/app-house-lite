package com.apphouse.audit.domain.port.out;

import com.apphouse.audit.domain.model.PurgeResult;
import java.time.Instant;

/**
 * Puerto de purga de registros anteriores a un instante de corte.
 */
public interface LogRetentionRepository {

    PurgeResult purgeBefore(Instant cutoff);
}
