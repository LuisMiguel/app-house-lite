package com.apphouse.auth.application.service;

import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.auth.domain.model.CurrentUser;
import com.apphouse.auth.domain.port.in.AuthMeUseCase;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.users.domain.model.User;
import java.util.Objects;
import java.util.Optional;

/**
 * Consulta el usuario autenticado actual revalidando que siga existiendo y {@code APPROVED};
 * resuelve su grupo si tiene uno asignado y existe.
 */
public class AuthMeService implements AuthMeUseCase {

    private final AuthorizationUseCase authorization;
    private final GroupRepository groupRepository;

    public AuthMeService(AuthorizationUseCase authorization, GroupRepository groupRepository) {
        this.authorization = Objects.requireNonNull(authorization, "authorization must not be null");
        this.groupRepository = Objects.requireNonNull(groupRepository, "groupRepository must not be null");
    }

    @Override
    public CurrentUser currentUser(String email) {
        AuthorizationContext context = authorization.authenticate(email);
        User user = context.actor();

        Long resolvedGroupId = null;
        String resolvedGroupName = null;
        int resolvedGroupVersion = 0;
        if (user.groupId() != null) {
            Optional<Group> group = groupRepository.findById(user.groupId());
            if (group.isPresent()) {
                resolvedGroupId = group.get().id();
                resolvedGroupName = group.get().name();
                resolvedGroupVersion = group.get().version();
            }
        }
        return new CurrentUser(
                user.email(), user.firstName(), user.lastName(), resolvedGroupId, resolvedGroupName,
                user.version(), resolvedGroupVersion);
    }
}
