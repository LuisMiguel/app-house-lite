package com.apphouse.authorization.example;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Repositorio en memoria del recurso de ejemplo usado solo en pruebas.
 */
public class InMemoryExampleResourceRepository {

    private final Map<Long, ExampleResource> store = new LinkedHashMap<>();
    private long sequence = 1L;

    public ExampleResource save(ExampleResource resource) {
        ExampleResource stored = resource.id() == null
                ? new ExampleResource(
                        sequence++, resource.moduleCode(), resource.name(), resource.groupId())
                : resource;
        store.put(stored.id(), stored);
        return stored;
    }

    public Optional<ExampleResource> findById(Long id) {
        return Optional.ofNullable(id == null ? null : store.get(id));
    }

    public List<ExampleResource> findByModuleCode(String moduleCode) {
        return new ArrayList<>(store.values().stream()
                .filter(resource -> resource.moduleCode().equals(moduleCode))
                .toList());
    }

    public void clear() {
        store.clear();
        sequence = 1L;
    }
}
