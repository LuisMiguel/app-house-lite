package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterNameDuplicatedException;
import com.apphouse.mailfilters.domain.model.MailFilterPage;
import com.apphouse.mailfilters.domain.model.MailFilterQuery;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

/**
 * Adaptador JPA del puerto {@link MailFilterRepository}. Traduce la violación del índice único
 * parcial de nombre por cuenta a {@link MailFilterNameDuplicatedException} y filtra por el alcance
 * de grupos visible a través del grupo de la cuenta propietaria.
 */
public class MailFilterPersistenceAdapter implements MailFilterRepository {

    private static final String NAME_UNIQUE_INDEX = "ux_mail_filter_account_name";

    private final MailFilterSpringDataRepository repository;
    private final MailFilterMapper mapper;

    public MailFilterPersistenceAdapter(
            MailFilterSpringDataRepository repository, MailFilterMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public MailFilter save(MailFilter filter) {
        try {
            return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(filter)));
        } catch (DataIntegrityViolationException ex) {
            if (isNameUniqueViolation(ex)) {
                throw new MailFilterNameDuplicatedException(
                        "A mail filter with this name already exists for the account");
            }
            throw ex;
        }
    }

    @Override
    public Optional<MailFilter> findActiveById(Long id) {
        return repository.findByIdAndDeletedFalse(id).map(mapper::toDomain);
    }

    @Override
    public List<MailFilter> findActiveByAccountId(Long accountId) {
        return repository.findByAccountIdAndActiveTrueAndDeletedFalseOrderByIdAsc(accountId)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<MailFilter> findAllActive() {
        return repository.findByActiveTrueAndDeletedFalseOrderByIdAsc()
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public boolean existsByAccountIdIncludingDeleted(Long accountId) {
        return repository.existsByAccountId(accountId);
    }

    @Override
    public boolean existsVisibleName(Long accountId, String name, Long excludeId) {
        if (excludeId == null) {
            return repository.existsByAccountIdAndDeletedFalseAndNameIgnoreCase(accountId, name);
        }
        return repository.existsByAccountIdAndDeletedFalseAndNameIgnoreCaseAndIdNot(
                accountId, name, excludeId);
    }

    @Override
    public MailFilterPage findVisiblePage(Set<Long> visibleGroupIds, MailFilterQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Mail filter query is required");
        }
        Specification<MailFilterJpaEntity> specification =
                MailFilterSpecifications.visibleTo(visibleGroupIds, query);
        PageRequest pageRequest = PageRequest.of(
                query.page(), query.size(), Sort.by(Sort.Order.asc("id")));
        Page<MailFilterJpaEntity> result = repository.findAll(specification, pageRequest);
        List<MailFilter> content = result.getContent().stream()
                .map(mapper::toDomain)
                .toList();
        return new MailFilterPage(
                content, query.page(), query.size(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Override
    public void deleteById(Long id) {
        repository.deleteById(id);
        repository.flush();
    }

    private static boolean isNameUniqueViolation(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains(NAME_UNIQUE_INDEX)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
