package com.apphouse.modules.application.service;

import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.model.ModuleNotFoundException;
import com.apphouse.modules.domain.model.ModuleUpdateCommand;
import com.apphouse.modules.domain.model.SystemModuleProtectedException;
import com.apphouse.modules.domain.port.in.ModuleCatalogUseCase;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import java.util.Comparator;
import java.util.List;

/**
 * Caso de uso del catálogo de módulos. Java puro: el bean se registra en una configuración de
 * infraestructura. La autorización se delega en el motor transversal {@link AuthorizationUseCase}.
 */
public class ModuleCatalogService implements ModuleCatalogUseCase {

    private final AuthorizationUseCase authorization;
    private final ModuleRepository moduleRepository;

    public ModuleCatalogService(
            AuthorizationUseCase authorization, ModuleRepository moduleRepository) {
        this.authorization = authorization;
        this.moduleRepository = moduleRepository;
    }

    @Override
    public List<Module> listModules(String actorEmail) {
        authorization.authorizeModule(actorEmail, DeclaredModule.MODULES.code());
        return moduleRepository.findAll().stream()
                .sorted(Comparator.comparing(Module::code))
                .toList();
    }

    @Override
    public Module getModule(String actorEmail, String code) {
        authorization.authorizeModule(actorEmail, DeclaredModule.MODULES.code());
        return moduleRepository.findByCode(code)
                .orElseThrow(() -> new ModuleNotFoundException(code));
    }

    @Override
    public Module updateModule(String actorEmail, String code, ModuleUpdateCommand command) {
        AuthorizationContext context =
                authorization.authorizeModule(actorEmail, DeclaredModule.MODULES.code());
        authorization.requireWrite(context);
        Module current = moduleRepository.findByCode(code)
                .orElseThrow(() -> new ModuleNotFoundException(code));
        if (!command.active() && DeclaredModule.isSystemCode(current.code())) {
            throw new SystemModuleProtectedException(current.code());
        }
        Module updated = current.withDetails(
                command.name(), command.description(), command.active(), command.version());
        return moduleRepository.save(updated);
    }
}
