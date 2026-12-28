package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.authorization.infrastructure.persistence.GroupScopeSpecification;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountEmailDuplicatedException;
import com.apphouse.mailbox.domain.model.MailAccountPage;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

/**
 * Adaptador JPA del puerto {@link MailAccountRepository}. Traduce la violación del índice único de
 * email a {@link MailAccountEmailDuplicatedException} y filtra por el alcance de grupos visible.
 */
public class MailAccountPersistenceAdapter implements MailAccountRepository {

    private static final String EMAIL_UNIQUE_INDEX = "ux_mail_account_email";

    private final MailAccountSpringDataRepository repository;
    private final MailAccountMapper mapper;

    public MailAccountPersistenceAdapter(
            MailAccountSpringDataRepository repository, MailAccountMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public MailAccount save(MailAccount account) {
        try {
            return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(account)));
        } catch (DataIntegrityViolationException ex) {
            if (isEmailUniqueViolation(ex)) {
                throw new MailAccountEmailDuplicatedException(
                        "A mail account already uses this email");
            }
            throw ex;
        }
    }

    @Override
    public Optional<MailAccount> findById(Long id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<MailAccount> findByEmailIgnoreCase(String email) {
        return repository.findByEmailIgnoreCase(email).map(mapper::toDomain);
    }

    @Override
    public List<MailAccount> findByStatus(MailAccountStatus status) {
        return repository.findByStatusOrderByIdAsc(status).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public MailAccountPage findVisiblePage(Set<Long> visibleGroupIds, int page, int size) {
        Specification<MailAccountJpaEntity> specification =
                GroupScopeSpecification.withinScope("groupId", visibleGroupIds, false);
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Order.asc("id")));
        Page<MailAccountJpaEntity> result = repository.findAll(specification, pageRequest);
        List<MailAccount> content = result.getContent().stream()
                .map(mapper::toDomain)
                .toList();
        return new MailAccountPage(
                content, page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Override
    public List<MailAccount> findVisibleByGroupIds(Set<Long> groupIds) {
        Specification<MailAccountJpaEntity> specification =
                GroupScopeSpecification.withinScope("groupId", groupIds, false);
        return repository.findAll(specification, Sort.by(Sort.Order.asc("id"))).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public void deleteById(Long id) {
        repository.deleteById(id);
        repository.flush();
    }

    private static boolean isEmailUniqueViolation(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains(EMAIL_UNIQUE_INDEX)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
