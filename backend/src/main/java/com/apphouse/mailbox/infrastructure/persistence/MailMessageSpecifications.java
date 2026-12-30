package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailMessageFilter;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Especificaciones JPA de filtrado del listado de correos de una cuenta. Los filtros de texto
 * contienen sin distinguir mayúsculas y escapan los comodines {@code %}, {@code _} y {@code \}.
 */
public final class MailMessageSpecifications {

    private static final char ESCAPE_CHAR = '\\';

    private MailMessageSpecifications() {
    }

    public static Specification<MailMessageJpaEntity> filterBy(
            Long accountId, MailMessageFilter filter) {
        MailMessageFilter effective = filter == null ? MailMessageFilter.empty() : filter;
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("accountId"), accountId));
            addContains(predicates, root, criteriaBuilder, "sender", effective.sender());
            addContains(predicates, root, criteriaBuilder, "subject", effective.subject());
            if (effective.from() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(
                        root.get("receivedAt"), effective.from()));
            }
            if (effective.to() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(
                        root.get("receivedAt"), effective.to()));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * Prefiltro SQL seguro de candidatos para la coincidencia de filtros de correo: cuenta, fecha
     * desde inclusiva y {@code has_attachments} exacto cuando el filtro lo indica.
     */
    public static Specification<MailMessageJpaEntity> matchCandidates(
            Long accountId, Instant receivedFrom, Boolean hasAttachments) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("accountId"), accountId));
            if (receivedFrom != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(
                        root.get("receivedAt"), receivedFrom));
            }
            if (hasAttachments != null) {
                predicates.add(criteriaBuilder.equal(
                        root.get("hasAttachments"), hasAttachments));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * Candidatos a reconciliación de adjuntos: mensajes de la cuenta sin adjuntos declarados y sin
     * filas en {@code mail_attachment}, posteriores al {@code afterId} indicado.
     */
    public static Specification<MailMessageJpaEntity> reconciliationCandidates(
            Long accountId, Long afterId) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("accountId"), accountId));
            predicates.add(criteriaBuilder.isFalse(root.get("hasAttachments")));
            if (afterId != null) {
                predicates.add(criteriaBuilder.greaterThan(root.get("id"), afterId));
            }
            Subquery<Long> attachmentSubquery = query.subquery(Long.class);
            Root<MailAttachmentJpaEntity> attachment =
                    attachmentSubquery.from(MailAttachmentJpaEntity.class);
            attachmentSubquery
                    .select(attachment.get("id"))
                    .where(criteriaBuilder.equal(attachment.get("messageId"), root.get("id")));
            predicates.add(criteriaBuilder.not(criteriaBuilder.exists(attachmentSubquery)));
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static void addContains(
            List<Predicate> predicates,
            Root<MailMessageJpaEntity> root,
            CriteriaBuilder criteriaBuilder,
            String field,
            String term) {
        if (term == null || term.isBlank()) {
            return;
        }
        String pattern = "%" + escapeLike(term.trim().toLowerCase(Locale.ROOT)) + "%";
        predicates.add(criteriaBuilder.like(
                criteriaBuilder.lower(root.get(field)), pattern, ESCAPE_CHAR));
    }

    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
