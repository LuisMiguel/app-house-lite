package com.apphouse.auth.application.service;

import com.apphouse.auth.domain.model.AccessDenialReason;
import com.apphouse.auth.domain.model.AuthAccessDeniedException;
import com.apphouse.auth.domain.model.CurrentUser;
import com.apphouse.auth.domain.port.in.AuthMeUseCase;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.users.domain.model.InvalidEmailException;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserRepository;
import java.util.Objects;
import java.util.Optional;

/**
 * Consulta el usuario autenticado actual revalidando que siga existiendo y {@code APPROVED};
 * resuelve su grupo si tiene uno asignado y existe.
 */
public class AuthMeService implements AuthMeUseCase {

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;

    public AuthMeService(UserRepository userRepository, GroupRepository groupRepository) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.groupRepository = Objects.requireNonNull(groupRepository, "groupRepository must not be null");
    }

    @Override
    public CurrentUser currentUser(String email) {
        if (email == null || email.isBlank()) {
            throw new AuthAccessDeniedException(AccessDenialReason.USER_PENDING);
        }
        User user;
        try {
            String normalizedEmail = User.normalizeEmail(email);
            user = userRepository.findByEmail(normalizedEmail)
                    .orElseThrow(() -> new AuthAccessDeniedException(AccessDenialReason.USER_PENDING));
        } catch (InvalidEmailException ex) {
            throw new AuthAccessDeniedException(AccessDenialReason.USER_PENDING);
        }
        if (user.status() != UserStatus.APPROVED) {
            throw new AuthAccessDeniedException(reasonFor(user.status()));
        }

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

    private static AccessDenialReason reasonFor(UserStatus status) {
        return switch (status) {
            case PENDING -> AccessDenialReason.USER_PENDING;
            case REJECTED -> AccessDenialReason.USER_REJECTED;
            case DISABLED -> AccessDenialReason.USER_DISABLED;
            case APPROVED -> null;
        };
    }
}
