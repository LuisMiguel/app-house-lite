package com.apphouse.users.infrastructure.persistence;

import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import java.util.List;

/**
 * Adaptador JPA del puerto {@link UserModuleRoleRepository}.
 */
public class UserModuleRolePersistenceAdapter implements UserModuleRoleRepository {

    private final UserModuleRoleSpringDataRepository repository;
    private final UserModuleRoleMapper mapper;

    public UserModuleRolePersistenceAdapter(
            UserModuleRoleSpringDataRepository repository, UserModuleRoleMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public List<UserModuleRole> findByUserId(Long userId) {
        return repository.findByUserId(userId).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public boolean existsAdminForModule(String moduleCode) {
        return repository.existsAdminForModule(moduleCode);
    }

    @Override
    public UserModuleRole save(UserModuleRole userModuleRole) {
        return mapper.toDomain(repository.save(mapper.toEntity(userModuleRole)));
    }

    @Override
    public void upsert(UserModuleRole userModuleRole) {
        repository.upsert(
                userModuleRole.userId(),
                userModuleRole.moduleId(),
                userModuleRole.role().name());
    }

    @Override
    public void deleteByUserIdAndModuleId(Long userId, Long moduleId) {
        repository.deleteByUserIdAndModuleId(userId, moduleId);
    }

    @Override
    public void deleteByUserId(Long userId) {
        repository.deleteByUserId(userId);
    }

    @Override
    public boolean existsApprovedAdminForModuleExcluding(
            String moduleCode, Long excludedUserId) {
        return repository.existsApprovedAdminForModuleExcluding(moduleCode, excludedUserId);
    }
}
