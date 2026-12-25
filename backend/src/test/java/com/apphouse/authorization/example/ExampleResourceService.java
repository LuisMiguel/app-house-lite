package com.apphouse.authorization.example;

import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ScopeFilter;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import java.util.List;

/**
 * Servicio de ejemplo solo para pruebas: aplica el motor de autorización y el filtro reutilizable
 * {@link ScopeFilter} sobre un recurso asociado a grupo en dos módulos con roles distintos.
 */
public class ExampleResourceService {

    private final AuthorizationUseCase authorization;
    private final InMemoryExampleResourceRepository repository;
    private final ScopeFilter scopeFilter = new ScopeFilter();

    public ExampleResourceService(
            AuthorizationUseCase authorization,
            InMemoryExampleResourceRepository repository) {
        this.authorization = authorization;
        this.repository = repository;
    }

    public List<ExampleResource> list(String actorEmail, String moduleCode) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, moduleCode);
        authorization.requireScopeAvailable(context);
        return repository.findByModuleCode(moduleCode).stream()
                .filter(scopeFilter.byGroup(ExampleResource::groupId, context.scope()))
                .toList();
    }

    public ExampleResource get(String actorEmail, String moduleCode, Long resourceId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, moduleCode);
        ExampleResource resource = repository.findById(resourceId)
                .filter(found -> found.moduleCode().equals(moduleCode))
                .orElseThrow(() -> new ScopeViolationException(
                        "Resource is not visible: " + resourceId));
        authorization.requireElementInScope(context, resource.groupId());
        return resource;
    }

    public ExampleResource create(
            String actorEmail, String moduleCode, String name, Long groupId) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, moduleCode);
        authorization.requireGroupInScope(context, groupId);
        authorization.requireWrite(context);
        return repository.save(new ExampleResource(null, moduleCode, name, groupId));
    }
}
