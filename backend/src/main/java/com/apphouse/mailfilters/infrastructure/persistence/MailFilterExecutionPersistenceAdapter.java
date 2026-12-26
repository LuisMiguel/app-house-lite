package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.MailFilterExecution;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionPage;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionView;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Adaptador JPA del puerto {@link MailFilterExecutionRepository}. Las páginas cruzan
 * {@code mail_message} en una consulta y el reproceso reinicia las filas elegidas de forma atómica.
 */
public class MailFilterExecutionPersistenceAdapter implements MailFilterExecutionRepository {

    private static final List<MailFilterExecutionStatus> RETRYABLE_STATUSES =
            List.of(MailFilterExecutionStatus.ERROR, MailFilterExecutionStatus.FAILED);

    private final MailFilterExecutionSpringDataRepository repository;
    private final MailFilterExecutionMapper mapper;

    public MailFilterExecutionPersistenceAdapter(
            MailFilterExecutionSpringDataRepository repository, MailFilterExecutionMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<MailFilterExecution> find(Long filterId, Long messageId) {
        if (filterId == null || messageId == null) {
            throw new IllegalArgumentException("Mail filter id and message id are required");
        }
        return repository.findById(new MailFilterExecutionId(filterId, messageId))
                .map(mapper::toDomain);
    }

    @Override
    public MailFilterExecution save(MailFilterExecution execution) {
        if (execution == null) {
            throw new IllegalArgumentException("Mail filter execution is required");
        }
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(execution)));
    }

    @Override
    public int resetForReprocess(Long filterId, boolean all, Instant now) {
        if (filterId == null || now == null) {
            throw new IllegalArgumentException("Mail filter id and timestamp are required");
        }
        if (all) {
            return repository.resetAllForReprocess(
                    filterId, now, MailFilterExecutionStatus.PENDING);
        }
        return repository.resetRetryableForReprocess(
                filterId, now, MailFilterExecutionStatus.PENDING, RETRYABLE_STATUSES);
    }

    @Override
    public MailFilterExecutionPage findPage(
            Long filterId, MailFilterExecutionStatus status, int page, int size) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required");
        }
        Pageable pageable = PageRequest.of(page, size);
        Page<MailFilterExecutionViewRow> result = status == null
                ? repository.findViewsByFilterId(filterId, pageable)
                : repository.findViewsByFilterIdAndStatus(filterId, status, pageable);
        List<MailFilterExecutionView> content = result.getContent().stream()
                .map(MailFilterExecutionPersistenceAdapter::toView)
                .toList();
        return new MailFilterExecutionPage(
                content, page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Override
    public Map<MailFilterExecutionStatus, Long> countByStatus(Long filterId) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required");
        }
        Map<MailFilterExecutionStatus, Long> counts = new EnumMap<>(MailFilterExecutionStatus.class);
        for (Object[] row : repository.countByStatus(filterId)) {
            counts.put((MailFilterExecutionStatus) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }

    @Override
    public Optional<MailFilterExecutionStatus> findStatus(Long filterId, Long messageId) {
        if (filterId == null || messageId == null) {
            throw new IllegalArgumentException("Mail filter id and message id are required");
        }
        return repository.findById(new MailFilterExecutionId(filterId, messageId))
                .map(MailFilterExecutionJpaEntity::getStatus);
    }

    @Override
    public boolean existsByFilterId(Long filterId) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required");
        }
        return repository.existsByFilterId(filterId);
    }

    private static MailFilterExecutionView toView(MailFilterExecutionViewRow row) {
        return new MailFilterExecutionView(
                row.getMessageId(),
                row.getStatus(),
                row.getAttempts(),
                row.getLastError(),
                row.getLastAttemptAt(),
                row.getNextAttemptAt(),
                row.getProcessedAt(),
                row.getSubject(),
                row.getSender(),
                row.getReceivedAt());
    }
}
