package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailSyncState;
import com.apphouse.mailbox.domain.port.out.MailSyncStateRepository;
import java.util.Optional;

/**
 * Adaptador JPA del puerto {@link MailSyncStateRepository}.
 */
public class MailSyncStatePersistenceAdapter implements MailSyncStateRepository {

    private final MailSyncStateSpringDataRepository repository;
    private final MailSyncStateMapper mapper;

    public MailSyncStatePersistenceAdapter(
            MailSyncStateSpringDataRepository repository, MailSyncStateMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<MailSyncState> findByAccountId(Long accountId) {
        return repository.findById(accountId).map(mapper::toDomain);
    }

    @Override
    public MailSyncState save(MailSyncState state) {
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(state)));
    }
}
