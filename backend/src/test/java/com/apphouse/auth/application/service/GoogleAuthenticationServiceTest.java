package com.apphouse.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apphouse.auth.domain.model.AccessDenialReason;
import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.model.AccessEventOutcome;
import com.apphouse.auth.domain.model.AuthAccessDeniedException;
import com.apphouse.auth.domain.model.GoogleIdentity;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class GoogleAuthenticationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-21T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private UserRepository userRepository;
    private AccessEventPublisher publisher;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        publisher = mock(AccessEventPublisher.class);
    }

    private GoogleAuthenticationService service(List<String> domains) {
        return new GoogleAuthenticationService(userRepository, publisher, domains, CLOCK);
    }

    private static GoogleIdentity identity(String email) {
        return new GoogleIdentity(email, "Ada", "Lovelace", true, "sub-1");
    }

    private static User user(String email, UserStatus status) {
        return new User(10L, email, "Ada", "Lovelace", status, null,
                Instant.parse("2026-01-01T00:00:00Z"), null, null);
    }

    @Test
    void approvedUserCompletesLoginAndPublishesSuccessEvent() {
        User approved = user("ada@gmail.com", UserStatus.APPROVED);
        when(userRepository.findByEmail("ada@gmail.com")).thenReturn(Optional.of(approved));

        User result = service(List.of("gmail.com")).login(identity("ada@gmail.com"));

        assertThat(result).isSameAs(approved);
        verify(userRepository, never()).save(any());
        ArgumentCaptor<AccessEvent> event = ArgumentCaptor.forClass(AccessEvent.class);
        verify(publisher).publish(event.capture());
        assertThat(event.getValue().email()).isEqualTo("ada@gmail.com");
        assertThat(event.getValue().outcome()).isEqualTo(AccessEventOutcome.SUCCESS);
        assertThat(event.getValue().reason()).isNull();
        assertThat(event.getValue().occurredAt()).isEqualTo(NOW);
    }

    @Test
    void newUserIsSavedAsPendingBeforeDenial() {
        when(userRepository.findByEmail("new@gmail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service(List.of("gmail.com")).login(
                new GoogleIdentity(" New@Gmail.com ", " Ada ", " Lovelace ", true, "sub-2")))
                .isInstanceOf(AuthAccessDeniedException.class)
                .extracting(ex -> ((AuthAccessDeniedException) ex).reason())
                .isEqualTo(AccessDenialReason.USER_PENDING);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().id()).isNull();
        assertThat(saved.getValue().email()).isEqualTo("new@gmail.com");
        assertThat(saved.getValue().firstName()).isEqualTo("Ada");
        assertThat(saved.getValue().lastName()).isEqualTo("Lovelace");
        assertThat(saved.getValue().status()).isEqualTo(UserStatus.PENDING);
        assertThat(saved.getValue().groupId()).isNull();
        assertThat(saved.getValue().createdAt()).isEqualTo(NOW);
        assertThat(saved.getValue().approvedAt()).isNull();
        assertThat(saved.getValue().lastAccessAt()).isNull();

        InOrder order = inOrder(userRepository, publisher);
        order.verify(userRepository).save(any(User.class));
        order.verify(publisher).publish(any(AccessEvent.class));
        ArgumentCaptor<AccessEvent> event = ArgumentCaptor.forClass(AccessEvent.class);
        verify(publisher).publish(event.capture());
        assertThat(event.getValue().outcome()).isEqualTo(AccessEventOutcome.DENIED);
        assertThat(event.getValue().reason()).isEqualTo(AccessDenialReason.USER_PENDING);
    }

    @Test
    void pendingUserIsDeniedWithoutSaving() {
        when(userRepository.findByEmail("ada@gmail.com"))
                .thenReturn(Optional.of(user("ada@gmail.com", UserStatus.PENDING)));

        assertDenied(identity("ada@gmail.com"), AccessDenialReason.USER_PENDING);
        verify(userRepository, never()).save(any());
    }

    @Test
    void rejectedUserIsDeniedWithoutSaving() {
        when(userRepository.findByEmail("ada@gmail.com"))
                .thenReturn(Optional.of(user("ada@gmail.com", UserStatus.REJECTED)));

        assertDenied(identity("ada@gmail.com"), AccessDenialReason.USER_REJECTED);
        verify(userRepository, never()).save(any());
    }

    @Test
    void disabledUserIsDeniedWithoutSaving() {
        when(userRepository.findByEmail("ada@gmail.com"))
                .thenReturn(Optional.of(user("ada@gmail.com", UserStatus.DISABLED)));

        assertDenied(identity("ada@gmail.com"), AccessDenialReason.USER_DISABLED);
        verify(userRepository, never()).save(any());
    }

    @Test
    void unverifiedEmailIsDeniedBeforeRepositoryAccess() {
        GoogleIdentity unverified = new GoogleIdentity(
                "Spam@Gmail.com", "Ada", "Lovelace", false, "sub-3");

        assertDenied(unverified, AccessDenialReason.EMAIL_NOT_VERIFIED, "spam@gmail.com");
        verifyNoInteractions(userRepository);
    }

    @Test
    void nullIdentityIsDeniedAsUnverified() {
        assertThatThrownBy(() -> service(List.of("gmail.com")).login(null))
                .isInstanceOf(AuthAccessDeniedException.class)
                .extracting(ex -> ((AuthAccessDeniedException) ex).reason())
                .isEqualTo(AccessDenialReason.EMAIL_NOT_VERIFIED);
        verifyNoInteractions(userRepository);
    }

    @Test
    void disallowedDomainIsDenied() {
        assertDenied(identity("ada@example.com"), AccessDenialReason.DOMAIN_NOT_ALLOWED,
                "ada@example.com");
        verifyNoInteractions(userRepository);
    }

    @Test
    void configuredDomainsAreNormalizedAndComparedCaseInsensitively() {
        when(userRepository.findByEmail("ada@example.com"))
                .thenReturn(Optional.of(user("ada@example.com", UserStatus.APPROVED)));

        User result = service(List.of(" Example.COM ", "example.com", "OTHER.org"))
                .login(identity(" Ada@EXAMPLE.com "));

        assertThat(result.email()).isEqualTo("ada@example.com");
        verify(publisher).publish(any(AccessEvent.class));
    }

    @Test
    void defaultGmailDomainRejectsOtherConfiguredDomains() {
        assertDenied(identity("ada@example.com"), AccessDenialReason.DOMAIN_NOT_ALLOWED,
                "ada@example.com");
    }

    @Test
    void malformedEmailIsDeniedAsDisallowedDomain() {
        assertDenied(identity("not-an-email"), AccessDenialReason.DOMAIN_NOT_ALLOWED,
                "not-an-email");
        verifyNoInteractions(userRepository);
    }

    @Test
    void missingFirstNameIsDeniedAsIncompleteProfile() {
        GoogleIdentity incomplete = new GoogleIdentity(
                "ada@gmail.com", "  ", "Lovelace", true, "sub-4");

        assertDenied(incomplete, AccessDenialReason.PROFILE_INCOMPLETE);
        verifyNoInteractions(userRepository);
    }

    @Test
    void missingLastNameIsDeniedAsIncompleteProfile() {
        GoogleIdentity incomplete = new GoogleIdentity(
                "ada@gmail.com", "Ada", null, true, "sub-5");

        assertDenied(incomplete, AccessDenialReason.PROFILE_INCOMPLETE);
        verifyNoInteractions(userRepository);
    }

    @Test
    void emptyConfiguredDomainSetDeniesAllDomains() {
        assertThatThrownBy(() -> service(List.of()).login(identity("ada@gmail.com")))
                .isInstanceOf(AuthAccessDeniedException.class)
                .extracting(ex -> ((AuthAccessDeniedException) ex).reason())
                .isEqualTo(AccessDenialReason.DOMAIN_NOT_ALLOWED);
        ArgumentCaptor<AccessEvent> event = ArgumentCaptor.forClass(AccessEvent.class);
        verify(publisher).publish(event.capture());
        assertThat(event.getValue().email()).isEqualTo("ada@gmail.com");
        assertThat(event.getValue().outcome()).isEqualTo(AccessEventOutcome.DENIED);
        assertThat(event.getValue().reason()).isEqualTo(AccessDenialReason.DOMAIN_NOT_ALLOWED);
        assertThat(event.getValue().occurredAt()).isEqualTo(NOW);
        verifyNoInteractions(userRepository);
    }

    private void assertDenied(GoogleIdentity identity, AccessDenialReason expected) {
        assertDenied(identity, expected, identity.email().trim().toLowerCase());
    }

    private void assertDenied(GoogleIdentity identity, AccessDenialReason expected, String email) {
        assertThatThrownBy(() -> service(List.of("gmail.com")).login(identity))
                .isInstanceOf(AuthAccessDeniedException.class)
                .extracting(ex -> ((AuthAccessDeniedException) ex).reason())
                .isEqualTo(expected);
        ArgumentCaptor<AccessEvent> event = ArgumentCaptor.forClass(AccessEvent.class);
        verify(publisher).publish(event.capture());
        assertThat(event.getValue().email()).isEqualTo(email);
        assertThat(event.getValue().outcome()).isEqualTo(AccessEventOutcome.DENIED);
        assertThat(event.getValue().reason()).isEqualTo(expected);
        assertThat(event.getValue().occurredAt()).isEqualTo(NOW);
    }
}
