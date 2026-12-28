package com.apphouse.mailbox.domain.port.out;

import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountPage;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Puerto de persistencia de cuentas de correo. Expone modelos de dominio, nunca entidades JPA.
 */
public interface MailAccountRepository {

    MailAccount save(MailAccount account);

    Optional<MailAccount> findById(Long id);

    Optional<MailAccount> findByEmailIgnoreCase(String email);

    List<MailAccount> findByStatus(MailAccountStatus status);

    MailAccountPage findVisiblePage(Set<Long> visibleGroupIds, int page, int size);

    List<MailAccount> findVisibleByGroupIds(Set<Long> groupIds);

    void deleteById(Long id);
}
