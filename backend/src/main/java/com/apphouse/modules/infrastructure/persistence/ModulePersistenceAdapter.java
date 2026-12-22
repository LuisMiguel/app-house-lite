package com.apphouse.modules.infrastructure.persistence;

import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import java.util.List;
import java.util.Optional;

/**
 * Adaptador JPA del puerto {@link ModuleRepository}.
 */
public class ModulePersistenceAdapter implements ModuleRepository {

    private final ModuleSpringDataRepository repository;
    private final ModuleMapper mapper;

    public ModulePersistenceAdapter(ModuleSpringDataRepository repository, ModuleMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<Module> findByCode(String code) {
        return repository.findByCode(code).map(mapper::toDomain);
    }

    @Override
    public List<Module> findAll() {
        return repository.findAll().stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public Module save(Module module) {
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(module)));
    }
}
