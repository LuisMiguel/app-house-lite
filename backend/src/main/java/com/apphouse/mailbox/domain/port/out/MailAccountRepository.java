package com.apphouse.mailbox.domain.port.out;

import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountPage;
import java.util.Optional;
import java.util.Set;

/**
 * Puerto de persistencia de cuentas de correo. Expone modelos de dominio, nunca entidades JPA.
 */
public interface MailAccountRepository {

    MailAccount save(MailAccount account);

    Optional<MailAccount> findById(Long id);

    Optional<MailAccount> findByEmailIgnoreCase(String email);

    MailAccountPage findVisiblePage(Set<Long> visibleGroupIds, int page, int size);

    void deleteById(Long id);
}
