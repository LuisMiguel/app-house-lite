package com.apphouse.users.infrastructure.persistence;

import com.apphouse.authorization.infrastructure.persistence.GroupScopeSpecification;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserQuery;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserRepository;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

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
    public boolean existsByGroupId(Long groupId) {
        return repository.existsByGroupId(groupId);
    }

    @Override
    public List<User> findByGroupId(Long groupId, int page, int size) {
        return repository.findByGroupIdOrderByIdAsc(groupId, PageRequest.of(page, size)).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public long countByGroupId(Long groupId) {
        return repository.countByGroupId(groupId);
    }

    @Override
    public List<User> findVisible(UserQuery query, int page, int size) {
        Specification<UserJpaEntity> specification =
                visibleSpecification(query).and(pendingFirstOrderSpecification());
        return repository.findAll(specification, PageRequest.of(page, size))
                .getContent()
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public long countVisible(UserQuery query) {
        return repository.count(visibleSpecification(query));
    }

    @Override
    public List<User> findApprovedAdminsForModuleInGroup(String moduleCode, Long groupId) {
        return repository.findApprovedAdminsForModuleInGroup(moduleCode, groupId).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public User save(User user) {
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(user)));
    }

    private static Specification<UserJpaEntity> pendingFirstOrderSpecification() {
        return (root, criteriaQuery, builder) -> {
            if (criteriaQuery.getResultType() != Long.class
                    && criteriaQuery.getResultType() != long.class) {
                criteriaQuery.orderBy(
                        builder.asc(builder.selectCase()
                                .when(builder.equal(root.get("status"), UserStatus.PENDING), 0)
                                .otherwise(1)),
                        builder.asc(root.get("id")));
            }
            return builder.conjunction();
        };
    }

    private static Specification<UserJpaEntity> visibleSpecification(UserQuery query) {
        Specification<UserJpaEntity> specification = (root, cq, builder) -> builder.conjunction();
        if (query.status() != null) {
            specification = specification.and((root, cq, builder) ->
                    builder.equal(root.get("status"), query.status()));
        }
        if (query.groupId() != null) {
            specification = specification.and((root, cq, builder) ->
                    builder.equal(root.get("groupId"), query.groupId()));
        }
        return specification.and(GroupScopeSpecification.withinScope(
                "groupId", query.visibleGroupIds(), query.includeWithoutGroup()));
    }

    private static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
