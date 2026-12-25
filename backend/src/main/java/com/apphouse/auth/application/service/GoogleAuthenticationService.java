package com.apphouse.auth.application.service;

import com.apphouse.auth.domain.model.AccessDenialReason;
import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.model.AccessEventOutcome;
import com.apphouse.auth.domain.model.AuthAccessDeniedException;
import com.apphouse.auth.domain.model.ClientRequestInfo;
import com.apphouse.auth.domain.model.GoogleIdentity;
import com.apphouse.auth.domain.port.in.GoogleAuthenticationUseCase;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.users.domain.model.InvalidEmailException;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserNotificationPort;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Autenticación con Google: valida email verificado, dominio permitido y perfil completo;
 * provisiona usuarios nuevos en {@code PENDING} y solo deja completar el acceso a {@code APPROVED}.
 *
 * <p>No abre transacción: el alta {@code PENDING} se guarda mediante el repositorio y permanece
 * persistida aunque después se deniegue el acceso. El motivo del rechazo solo viaja en el evento
 * de dominio y en la excepción interna; nunca se registra ni se expone. Un fallo del publicador
 * de eventos no impide completar el login ni la denegación.</p>
 */
public class GoogleAuthenticationService implements GoogleAuthenticationUseCase {

    private final UserRepository userRepository;
    private final AccessEventPublisher accessEventPublisher;
    private final GroupRepository groupRepository;
    private final UserNotificationPort userNotificationPort;
    private final Set<String> allowedEmailDomains;
    private final Clock clock;

    public GoogleAuthenticationService(
            UserRepository userRepository,
            AccessEventPublisher accessEventPublisher,
            GroupRepository groupRepository,
            UserNotificationPort userNotificationPort,
            List<String> allowedEmailDomains,
            Clock clock) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.accessEventPublisher = Objects.requireNonNull(
                accessEventPublisher, "accessEventPublisher must not be null");
        this.groupRepository = Objects.requireNonNull(
                groupRepository, "groupRepository must not be null");
        this.userNotificationPort = Objects.requireNonNull(
                userNotificationPort, "userNotificationPort must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.allowedEmailDomains = allowedEmailDomains.stream()
                .filter(Objects::nonNull)
                .map(domain -> domain.trim().toLowerCase(Locale.ROOT))
                .filter(domain -> !domain.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public User login(GoogleIdentity identity, ClientRequestInfo requestInfo) {
        Instant now = clock.instant();
        String rawEmail = identity == null ? "" : safeEmail(identity.email());
        if (identity == null || !identity.emailVerified()) {
            return deny(rawEmail, AccessDenialReason.EMAIL_NOT_VERIFIED, now, requestInfo);
        }

        String normalizedEmail;
        try {
            normalizedEmail = User.normalizeEmail(identity.email());
        } catch (InvalidEmailException ex) {
            return deny(rawEmail, AccessDenialReason.DOMAIN_NOT_ALLOWED, now, requestInfo);
        }

        String domain = domainOf(normalizedEmail);
        if (domain == null || !allowedEmailDomains.contains(domain)) {
            return deny(normalizedEmail, AccessDenialReason.DOMAIN_NOT_ALLOWED, now, requestInfo);
        }

        if (isBlank(identity.firstName()) || isBlank(identity.lastName())) {
            return deny(normalizedEmail, AccessDenialReason.PROFILE_INCOMPLETE, now, requestInfo);
        }

        Optional<User> existing = userRepository.findByEmail(normalizedEmail);
        if (existing.isEmpty()) {
            User pending = new User(
                    null,
                    normalizedEmail,
                    identity.firstName().trim(),
                    identity.lastName().trim(),
                    UserStatus.PENDING,
                    null,
                    now,
                    null,
                    null);
            User savedPending = userRepository.save(pending);
            notifyPendingUser(savedPending);
            return deny(normalizedEmail, AccessDenialReason.USER_PENDING, now, requestInfo);
        }

        User user = existing.get();
        if (user.status() == UserStatus.APPROVED) {
            User updated = userRepository.save(
                    user.withNamesIfMissing(identity.firstName(), identity.lastName())
                            .withLastAccess(now));
            publishSafely(new AccessEvent(
                    normalizedEmail, AccessEventOutcome.SUCCESS, null, now,
                    ipOf(requestInfo), userAgentOf(requestInfo)));
            return updated;
        }
        return deny(normalizedEmail, reasonFor(user.status()), now, requestInfo);
    }

    private void notifyPendingUser(User pending) {
        if (pending == null) {
            return;
        }
        try {
            Optional<Group> root = groupRepository.findRoot();
            if (root.isEmpty()) {
                return;
            }
            List<User> admins = userRepository.findApprovedAdminsForModuleInGroup(
                    DeclaredModule.USERS.code(), root.get().id());
            if (admins != null && !admins.isEmpty()) {
                userNotificationPort.sendPendingUserNotice(pending, admins);
            }
        } catch (RuntimeException ignored) {
            // Un fallo al resolver destinatarios o notificar no altera el alta ni la respuesta.
        }
    }

    private User deny(
            String email,
            AccessDenialReason reason,
            Instant now,
            ClientRequestInfo requestInfo) {
        publishSafely(new AccessEvent(
                email, AccessEventOutcome.DENIED, reason, now,
                ipOf(requestInfo), userAgentOf(requestInfo)));
        throw new AuthAccessDeniedException(reason);
    }

    private void publishSafely(AccessEvent event) {
        try {
            accessEventPublisher.publish(event);
        } catch (RuntimeException ignored) {
            // Un fallo del registro de accesos no impide completar ni denegar el login (CA6).
        }
    }

    private static String ipOf(ClientRequestInfo requestInfo) {
        return requestInfo == null ? null : requestInfo.ip();
    }

    private static String userAgentOf(ClientRequestInfo requestInfo) {
        return requestInfo == null ? null : requestInfo.userAgent();
    }

    private static AccessDenialReason reasonFor(UserStatus status) {
        return switch (status) {
            case PENDING -> AccessDenialReason.USER_PENDING;
            case REJECTED -> AccessDenialReason.USER_REJECTED;
            case DISABLED -> AccessDenialReason.USER_DISABLED;
            case APPROVED -> null;
        };
    }

    private static String domainOf(String normalizedEmail) {
        int at = normalizedEmail.lastIndexOf('@');
        if (at < 0 || at == normalizedEmail.length() - 1) {
            return null;
        }
        return normalizedEmail.substring(at + 1);
    }

    private static String safeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
