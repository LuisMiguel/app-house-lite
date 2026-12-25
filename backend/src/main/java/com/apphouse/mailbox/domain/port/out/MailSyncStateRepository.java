package com.apphouse.mailbox.domain.port.out;

import com.apphouse.mailbox.domain.model.MailSyncState;
import java.util.Optional;

/**
 * Puerto de persistencia del estado de sincronización por cuenta.
 */
public interface MailSyncStateRepository {

    Optional<MailSyncState> findByAccountId(Long accountId);

    MailSyncState save(MailSyncState state);
}
