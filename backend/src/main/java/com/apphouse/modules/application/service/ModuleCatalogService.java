package com.apphouse.modules.application.service;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.model.ModuleNotFoundException;
import com.apphouse.modules.domain.model.ModuleUpdateCommand;
import com.apphouse.modules.domain.model.SystemModuleProtectedException;
import com.apphouse.modules.domain.port.in.ModuleCatalogUseCase;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import java.time.Clock;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Caso de uso del catálogo de módulos. Java puro: el bean se registra en una configuración de
 * infraestructura. La autorización se delega en el motor transversal {@link AuthorizationUseCase}.
 */
public class ModuleCatalogService implements ModuleCatalogUseCase {

    private final AuthorizationUseCase authorization;
    private final ModuleRepository moduleRepository;
    private final AuditLogRecorder auditLogRecorder;
    private final Clock clock;

    public ModuleCatalogService(
            AuthorizationUseCase authorization,
            ModuleRepository moduleRepository,
            AuditLogRecorder auditLogRecorder,
            Clock clock) {
        this.authorization = authorization;
        this.moduleRepository = moduleRepository;
        this.auditLogRecorder = auditLogRecorder;
        this.clock = clock;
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
        Module saved = moduleRepository.save(updated);
        recordAudit(new AuditEvent(
                context.actor().id(),
                AuditActions.MODULE_UPDATED,
                AuditEntityTypes.MODULE,
                saved.id(),
                null,
                values(
                        "name", current.name(),
                        "description", current.description(),
                        "active", current.active()),
                values(
                        "name", saved.name(),
                        "description", saved.description(),
                        "active", saved.active()),
                clock.instant()));
        return saved;
    }

    private void recordAudit(AuditEvent event) {
        try {
            auditLogRecorder.record(event);
        } catch (RuntimeException ignored) {
            // Un fallo de auditoría nunca altera la operación administrativa (CA6).
        }
    }

    private static Map<String, Object> values(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
