package com.apphouse.groups.infrastructure.persistence;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import java.util.List;
import java.util.Optional;

/**
 * Adaptador JPA del puerto {@link GroupRepository}.
 */
public class GroupPersistenceAdapter implements GroupRepository {

    private final GroupSpringDataRepository repository;
    private final GroupMapper mapper;

    public GroupPersistenceAdapter(GroupSpringDataRepository repository, GroupMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<Group> findById(Long id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<Group> findRoot() {
        return repository.findByParentIdIsNull().map(mapper::toDomain);
    }

    @Override
    public List<Group> findSubtreeIncludingSelf(Long groupId) {
        return repository.findSubtreeIncludingSelf(groupId).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public boolean existsByParentIdAndName(Long parentId, String name) {
        return repository.existsByParentIdAndName(parentId, name);
    }

    @Override
    public Group save(Group group) {
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(group)));
    }
}
