package com.apphouse.invoices.infrastructure.persistence;

import com.apphouse.authorization.infrastructure.persistence.GroupScopeSpecification;
import com.apphouse.invoices.domain.model.InvoiceQuery;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.jpa.domain.Specification;

/**
 * Especificaciones JPA de facturas visibles para el alcance de grupos del actor, con filtros
 * opcionales por proveedor, número de factura y documento parciales insensibles a mayúsculas y
 * rango inclusivo de fecha de emisión.
 */
public final class InvoiceSpecifications {

    private InvoiceSpecifications() {
    }

    public static Specification<InvoiceJpaEntity> filtered(
            Set<Long> visibleGroupIds, InvoiceQuery query) {
        Specification<InvoiceJpaEntity> scope = GroupScopeSpecification.withinScope(
                "ownerGroupId", visibleGroupIds, false);
        Specification<InvoiceJpaEntity> filters = (root, criteriaQuery, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query.supplier() != null) {
                predicates.add(criteriaBuilder.equal(
                        root.get("supplierCode"), query.supplier()));
            }
            if (query.invoiceNumber() != null) {
                String escaped = escapeLike(query.invoiceNumber().toLowerCase(Locale.ROOT));
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("invoiceNumber")),
                        "%" + escaped + "%",
                        '\\'));
            }
            if (query.documentNumber() != null) {
                String escaped = escapeLike(query.documentNumber().toLowerCase(Locale.ROOT));
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("documentNumber")),
                        "%" + escaped + "%",
                        '\\'));
            }
            if (query.from() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(
                        root.get("issueDate"), query.from()));
            }
            if (query.to() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(
                        root.get("issueDate"), query.to()));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
        return scope.and(filters);
    }

    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
