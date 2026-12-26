package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunInProgressException;
import com.apphouse.mailfilters.domain.model.MailFilterRunPage;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Adaptador JPA del puerto {@link MailFilterRunRepository}. Traduce la violación del índice único
 * parcial de run en curso por filtro a {@link MailFilterRunInProgressException}.
 */
public class MailFilterRunPersistenceAdapter implements MailFilterRunRepository {

    private static final String RUNNING_UNIQUE_INDEX = "ux_mail_filter_run_filter_running";

    private final MailFilterRunSpringDataRepository repository;
    private final MailFilterRunMapper mapper;

    public MailFilterRunPersistenceAdapter(
            MailFilterRunSpringDataRepository repository, MailFilterRunMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public MailFilterRun startRun(MailFilterRun run) {
        if (run == null) {
            throw new IllegalArgumentException("Mail filter run is required");
        }
        if (run.id() != null) {
            throw new IllegalArgumentException("New mail filter run must not have an id");
        }
        try {
            return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(run)));
        } catch (DataIntegrityViolationException ex) {
            if (isRunningUniqueViolation(ex)) {
                throw new MailFilterRunInProgressException(
                        "A mail filter run is already in progress for this filter");
            }
            throw ex;
        }
    }

    @Override
    public MailFilterRun finishRun(MailFilterRun run) {
        if (run == null) {
            throw new IllegalArgumentException("Mail filter run is required");
        }
        if (run.id() == null) {
            throw new IllegalArgumentException("Mail filter run id is required to finish it");
        }
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(run)));
    }

    @Override
    public Optional<MailFilterRun> findById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Mail filter run id is required");
        }
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<MailFilterRun> findUnfinishedByFilterId(Long filterId) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required");
        }
        return repository.findByFilterIdAndFinishedAtIsNullOrderByIdAsc(filterId).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public Optional<Instant> findLatestStartedAt(Long filterId) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required");
        }
        return Optional.ofNullable(repository.findMaxStartedAt(filterId));
    }

    @Override
    public MailFilterRunPage findRuns(Long filterId, int page, int size) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required");
        }
        Pageable pageable = PageRequest.of(page, size);
        Page<MailFilterRunJpaEntity> result =
                repository.findByFilterIdOrderByStartedAtDescIdDesc(filterId, pageable);
        List<MailFilterRun> content = result.getContent().stream()
                .map(mapper::toDomain)
                .toList();
        return new MailFilterRunPage(
                content, page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Override
    public boolean existsUnfinishedByFilterId(Long filterId) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required");
        }
        return repository.existsByFilterIdAndFinishedAtIsNull(filterId);
    }

    @Override
    public boolean existsByFilterId(Long filterId) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required");
        }
        return repository.existsByFilterId(filterId);
    }

    private static boolean isRunningUniqueViolation(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains(RUNNING_UNIQUE_INDEX)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
