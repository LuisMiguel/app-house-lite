package com.apphouse.users.infrastructure.persistence;

import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.port.out.UserRepository;
import java.util.Locale;
import java.util.Optional;

/**
 * Adaptador JPA del puerto {@link UserRepository}.
 */
public class UserPersistenceAdapter implements UserRepository {

    private final UserSpringDataRepository repository;
    private final UserMapper mapper;

    public UserPersistenceAdapter(UserSpringDataRepository repository, UserMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return repository.findByEmail(normalize(email)).map(mapper::toDomain);
    }

    @Override
    public Optional<User> findById(Long id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public boolean existsByEmail(String email) {
        return repository.existsByEmail(normalize(email));
    }

    @Override
    public User save(User user) {
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(user)));
    }

    private static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
