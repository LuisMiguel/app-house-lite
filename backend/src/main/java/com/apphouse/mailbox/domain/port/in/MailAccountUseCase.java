package com.apphouse.mailbox.domain.port.in;

import com.apphouse.mailbox.domain.model.CreateMailAccountCommand;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountPage;
import com.apphouse.mailbox.domain.model.MailAccountQuery;
import com.apphouse.mailbox.domain.model.UpdateMailAccountCommand;

/**
 * Puerto de entrada de gestión de cuentas de correo: CRUD y estados dentro del alcance del actor.
 */
public interface MailAccountUseCase {

    MailAccount createAccount(String actorEmail, CreateMailAccountCommand command);

    MailAccountPage listAccounts(String actorEmail, MailAccountQuery query);

    MailAccount getAccount(String actorEmail, Long accountId);

    MailAccount updateAccount(String actorEmail, Long accountId, UpdateMailAccountCommand command);

    void deleteAccount(String actorEmail, Long accountId);
}
