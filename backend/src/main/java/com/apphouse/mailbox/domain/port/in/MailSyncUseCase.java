package com.apphouse.mailbox.domain.port.in;

import com.apphouse.mailbox.domain.model.MailSyncStateView;

/**
 * Puerto de entrada de sincronización de cuentas de correo con Gmail.
 */
public interface MailSyncUseCase {

    void triggerManualSync(String actorEmail, Long accountId);

    MailSyncStateView getSyncState(String actorEmail, Long accountId);

    int syncConnectedAccounts();
}
