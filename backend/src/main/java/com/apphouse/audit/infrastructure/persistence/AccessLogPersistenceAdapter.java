package com.apphouse.audit.infrastructure.persistence;

import com.apphouse.audit.domain.model.AccessLogEntry;
import com.apphouse.audit.domain.model.AccessLogPage;
import com.apphouse.audit.domain.model.AccessLogQuery;
import com.apphouse.audit.domain.port.out.AccessLogRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Adaptador JPA del puerto {@link AccessLogRepository}.
 */
public class AccessLogPersistenceAdapter implements AccessLogRepository {

    private static final long EMPTY_GROUP_SENTINEL = -1L;

    private final AccessLogSpringDataRepository repository;
    private final AccessLogMapper mapper;

    public AccessLogPersistenceAdapter(
            AccessLogSpringDataRepository repository, AccessLogMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public AccessLogEntry save(AccessLogEntry entry) {
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(entry)));
    }

    @Override
    public AccessLogPage findVisible(
            AccessLogQuery query,
            Set<Long> visibleGroupIds,
            boolean includesRoot,
            int page,
            int size) {
        Long userId = query.userId();
        String type = query.type() == null ? null : query.type().name();
        Instant from = query.from();
        Instant to = query.to();
        List<Long> groups = visibleGroupIds == null || visibleGroupIds.isEmpty()
                ? List.of(EMPTY_GROUP_SENTINEL)
                : List.copyOf(visibleGroupIds);
        Pageable pageable = PageRequest.of(page, size);
        Page<AccessLogJpaEntity> result = repository.findVisible(
                userId, type, from, to, groups, includesRoot, pageable);
        List<AccessLogEntry> content = result.getContent().stream()
                .map(mapper::toDomain)
                .toList();
        return new AccessLogPage(
                content, page, size, result.getTotalElements(), result.getTotalPages());
    }
}
