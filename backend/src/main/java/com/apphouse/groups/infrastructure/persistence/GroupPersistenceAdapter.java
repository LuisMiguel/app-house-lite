package com.apphouse.groups.infrastructure.persistence;

import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupNameDuplicatedException;
import com.apphouse.groups.domain.port.out.GroupRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Adaptador JPA del puerto {@link GroupRepository}.
 */
public class GroupPersistenceAdapter implements GroupRepository {

    private static final String SIBLING_NAME_INDEX = "ux_app_group_sibling_name";
    private static final String ROOT_NAME_INDEX = "ux_app_group_root_name";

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
    public boolean existsByParentId(Long parentId) {
        return repository.existsByParentId(parentId);
    }

    @Override
    public boolean existsByParentIdAndName(Long parentId, String name) {
        return repository.existsByParentIdAndName(parentId, name);
    }

    @Override
    public boolean existsByParentIdAndNameAndIdNot(Long parentId, String name, Long excludedId) {
        return repository.existsByParentIdAndNameAndIdNot(parentId, name, excludedId);
    }

    @Override
    public Group save(Group group) {
        try {
            return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(group)));
        } catch (DataIntegrityViolationException ex) {
            if (isGroupNameUniqueViolation(ex)) {
                throw new GroupNameDuplicatedException("Group name already exists among siblings");
            }
            throw ex;
        }
    }

    @Override
    public void deleteById(Long id) {
        repository.deleteById(id);
        repository.flush();
    }

    private static boolean isGroupNameUniqueViolation(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            String message = current.getMessage();
            if (message != null
                    && (message.contains(SIBLING_NAME_INDEX) || message.contains(ROOT_NAME_INDEX))) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
