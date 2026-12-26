package com.apphouse.mailfilters.domain.port.out;

import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterPage;
import com.apphouse.mailfilters.domain.model.MailFilterQuery;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Puerto de persistencia de filtros de correo. Expone modelos de dominio, nunca entidades JPA.
 */
public interface MailFilterRepository {

    MailFilter save(MailFilter filter);

    Optional<MailFilter> findActiveById(Long id);

    List<MailFilter> findActiveByAccountId(Long accountId);

    List<MailFilter> findAllActive();

    boolean existsByAccountIdIncludingDeleted(Long accountId);

    boolean existsVisibleName(Long accountId, String name, Long excludeId);

    MailFilterPage findVisiblePage(Set<Long> visibleGroupIds, MailFilterQuery query);

    void deleteById(Long id);
}
