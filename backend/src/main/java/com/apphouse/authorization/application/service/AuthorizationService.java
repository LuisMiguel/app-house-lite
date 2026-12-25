package com.apphouse.authorization.application.service;

import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ModuleOperation;
import com.apphouse.authorization.domain.model.ModulePolicy;
import com.apphouse.authorization.domain.model.ScopeType;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.domain.model.InvalidEmailException;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserModuleRole;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Servicio de aplicación del motor de autorización. Java puro: sin caché, relee usuario, módulo,
 * roles y subárbol de grupos en cada llamada. Orden fijo: sesión/usuario {@code APPROVED} (401) →
 * acceso al módulo (404) → alcance del elemento o grupo (404) → rol de escritura (403).
 */
public class AuthorizationService implements AuthorizationUseCase {

    private final UserRepository userRepository;
    private final ModuleRepository moduleRepository;
    private final UserModuleRoleRepository userModuleRoleRepository;
    private final GroupRepository groupRepository;
    private final ModulePolicy modulePolicy;

    public AuthorizationService(
            UserRepository userRepository,
            ModuleRepository moduleRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            GroupRepository groupRepository) {
        this(userRepository, moduleRepository, userModuleRoleRepository, groupRepository,
                new ModulePolicy());
    }

    public AuthorizationService(
            UserRepository userRepository,
            ModuleRepository moduleRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            GroupRepository groupRepository,
            ModulePolicy modulePolicy) {
        this.userRepository = userRepository;
        this.moduleRepository = moduleRepository;
        this.userModuleRoleRepository = userModuleRoleRepository;
        this.groupRepository = groupRepository;
        this.modulePolicy = modulePolicy;
    }

    @Override
    public AuthorizationContext authenticate(String actorEmail) {
        User actor = requireApprovedActor(actorEmail);
        return new AuthorizationContext(
                actor, ModuleRole.NO_ACCESS, ScopeType.GLOBAL, AccessScope.empty());
    }

    @Override
    public AuthorizationContext authorizeModule(String actorEmail, String moduleCode) {
        User actor = requireApprovedActor(actorEmail);
        Module module = moduleRepository.findByCode(moduleCode)
                .filter(Module::active)
                .orElseThrow(() -> new ModuleInaccessibleException(
                        "Module is not accessible: " + moduleCode));
        ModuleRole role = resolveRole(actor.id(), module);
        if (role == ModuleRole.NO_ACCESS) {
            throw new ModuleInaccessibleException(
                    "No access role on module: " + moduleCode);
        }
        ScopeType scopeType = modulePolicy.scopeTypeFor(module.code());
        AccessScope scope = resolveScope(actor, scopeType);
        return new AuthorizationContext(actor, role, scopeType, scope);
    }

    @Override
    public void requireScopeAvailable(AuthorizationContext context) {
        if (context.scopeType() == ScopeType.GLOBAL) {
            return;
        }
        AccessScope scope = context.scope();
        Long actorGroupId = context.actor().groupId();
        if (actorGroupId == null || scope.visibleGroupIds().isEmpty()
                || !scope.containsGroup(actorGroupId)) {
            throw new ScopeViolationException(
                    "Actor has no visible scope for module subtree");
        }
    }

    @Override
    public void requireGroupInScope(AuthorizationContext context, Long groupId) {
        if (groupId == null) {
            throw new ScopeViolationException("Group is required");
        }
        if (!context.scope().containsGroup(groupId)) {
            throw new ScopeViolationException("Group is out of scope: " + groupId);
        }
        if (groupRepository.findById(groupId).isEmpty()) {
            throw new ScopeViolationException("Group not found: " + groupId);
        }
    }

    @Override
    public void requireElementInScope(AuthorizationContext context, Long ownerGroupId) {
        boolean visible = ownerGroupId == null
                ? context.scope().includesRoot()
                : context.scope().containsGroup(ownerGroupId);
        if (!visible) {
            throw new ScopeViolationException(
                    "Element is out of scope for owner group: " + ownerGroupId);
        }
    }

    @Override
    public void requireWrite(AuthorizationContext context) {
        if (!modulePolicy.allows(ModuleOperation.WRITE, context.role())) {
            throw new WriteOperationForbiddenException(
                    "Write operation requires ADMIN role");
        }
    }

    @Override
    public ModuleRole roleOn(Long userId, String moduleCode) {
        if (userId == null || moduleCode == null) {
            return ModuleRole.NO_ACCESS;
        }
        Optional<Module> module = moduleRepository.findByCode(moduleCode);
        if (module.isEmpty()) {
            return ModuleRole.NO_ACCESS;
        }
        return resolveRole(userId, module.get());
    }

    private User requireApprovedActor(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new AuthenticationRequiredException("Authenticated email is required");
        }
        String email;
        try {
            email = User.normalizeEmail(rawEmail);
        } catch (InvalidEmailException ex) {
            throw new AuthenticationRequiredException("Authenticated email is not valid");
        }
        User actor = userRepository.findByEmail(email)
                .orElseThrow(() -> new AuthenticationRequiredException(
                        "Authenticated user not found"));
        if (actor.status() != UserStatus.APPROVED) {
            throw new AuthenticationRequiredException("Authenticated user is not approved");
        }
        return actor;
    }

    private ModuleRole resolveRole(Long userId, Module module) {
        if (userId == null) {
            return ModuleRole.NO_ACCESS;
        }
        List<UserModuleRole> roles = userModuleRoleRepository.findByUserId(userId);
        if (roles == null) {
            return ModuleRole.NO_ACCESS;
        }
        return roles.stream()
                .filter(role -> module.id().equals(role.moduleId()))
                .map(UserModuleRole::role)
                .findFirst()
                .orElse(ModuleRole.NO_ACCESS);
    }

    private AccessScope resolveScope(User actor, ScopeType scopeType) {
        if (scopeType == ScopeType.GLOBAL) {
            return AccessScope.empty();
        }
        Long actorGroupId = actor.groupId();
        if (actorGroupId == null) {
            return AccessScope.empty();
        }
        List<Group> visibleGroups = groupRepository.findSubtreeIncludingSelf(actorGroupId);
        Set<Long> visibleIds = visibleGroups == null
                ? Set.of()
                : visibleGroups.stream().map(Group::id).collect(Collectors.toUnmodifiableSet());
        if (visibleIds.isEmpty() || !visibleIds.contains(actorGroupId)) {
            return AccessScope.empty();
        }
        boolean includesRoot = groupRepository.findRoot()
                .map(root -> visibleIds.contains(root.id()))
                .orElse(false);
        return new AccessScope(visibleIds, includesRoot);
    }
}
