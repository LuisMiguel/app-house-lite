package com.apphouse.audit.infrastructure.persistence;

import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.model.AuditLogEntry;
import com.apphouse.audit.domain.model.AuditLogPage;
import com.apphouse.audit.domain.model.AuditLogQuery;
import com.apphouse.audit.domain.port.out.AuditLogRepository;
import com.apphouse.authorization.infrastructure.persistence.GroupScopeSpecification;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

/**
 * Adaptador JPA del puerto {@link AuditLogRepository}. Reutiliza la especificación de alcance
 * por subárbol de grupos y ordena por fecha e id descendentes.
 */
public class AuditLogPersistenceAdapter implements AuditLogRepository {

    private final AuditLogSpringDataRepository repository;
    private final AuditLogMapper mapper;

    public AuditLogPersistenceAdapter(
            AuditLogSpringDataRepository repository, AuditLogMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public AuditLogEntry save(AuditEvent event) {
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(event)));
    }

    @Override
    public AuditLogPage findVisible(
            AuditLogQuery query,
            Set<Long> visibleGroupIds,
            boolean includesRoot,
            int page,
            int size) {
        Specification<AuditLogJpaEntity> specification =
                GroupScopeSpecification.withinScope("groupId", visibleGroupIds, includesRoot);
        if (query.actorId() != null) {
            specification = specification.and((root, cq, builder) ->
                    builder.equal(root.get("actorId"), query.actorId()));
        }
        if (query.action() != null) {
            specification = specification.and((root, cq, builder) ->
                    builder.equal(root.get("action"), query.action()));
        }
        if (query.from() != null) {
            specification = specification.and((root, cq, builder) ->
                    builder.greaterThanOrEqualTo(root.get("occurredAt"), query.from()));
        }
        if (query.to() != null) {
            specification = specification.and((root, cq, builder) ->
                    builder.lessThanOrEqualTo(root.get("occurredAt"), query.to()));
        }
        PageRequest pageRequest = PageRequest.of(
                page, size, Sort.by(
                        Sort.Order.desc("occurredAt"), Sort.Order.desc("id")));
        Page<AuditLogJpaEntity> result = repository.findAll(specification, pageRequest);
        List<AuditLogEntry> content = result.getContent().stream()
                .map(mapper::toDomain)
                .toList();
        return new AuditLogPage(
                content, page, size, result.getTotalElements(), result.getTotalPages());
    }
}
