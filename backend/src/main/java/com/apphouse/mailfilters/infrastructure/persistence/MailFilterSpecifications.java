package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailbox.infrastructure.persistence.MailAccountJpaEntity;
import com.apphouse.mailfilters.domain.model.MailFilterQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.domain.Specification;

/**
 * Especificaciones JPA de filtros visibles para el alcance de grupos del actor. La visibilidad se
 * decide por el grupo de la cuenta propietaria del filtro y nunca incluye filtros eliminados.
 */
public final class MailFilterSpecifications {

    private MailFilterSpecifications() {
    }

    public static Specification<MailFilterJpaEntity> visibleTo(
            Set<Long> visibleGroupIds, MailFilterQuery query) {
        Set<Long> visibleIds = visibleGroupIds == null ? Set.of() : visibleGroupIds;
        return (root, criteriaQuery, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (visibleIds.isEmpty()) {
                return criteriaBuilder.disjunction();
            }
            Subquery<Long> accountSubquery = criteriaQuery.subquery(Long.class);
            Root<MailAccountJpaEntity> account = accountSubquery.from(MailAccountJpaEntity.class);
            accountSubquery.select(account.get("id"))
                    .where(account.get("groupId").in(visibleIds));
            predicates.add(root.get("accountId").in(accountSubquery));
            predicates.add(criteriaBuilder.isFalse(root.get("deleted")));
            if (query != null) {
                if (query.accountId() != null) {
                    predicates.add(criteriaBuilder.equal(
                            root.get("accountId"), query.accountId()));
                }
                if (query.active() != null) {
                    predicates.add(criteriaBuilder.equal(
                            root.get("active"), query.active()));
                }
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
