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
import com.apphouse.auth.domain.model.ClientRequestInfo;
import com.apphouse.auth.domain.model.GoogleIdentity;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserNotificationPort;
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
    private static final ClientRequestInfo INFO =
            new ClientRequestInfo("203.0.113.5", "TestAgent/1.0");

    private UserRepository userRepository;
    private AccessEventPublisher publisher;
    private GroupRepository groupRepository;
    private UserNotificationPort notificationPort;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        publisher = mock(AccessEventPublisher.class);
        groupRepository = mock(GroupRepository.class);
        notificationPort = mock(UserNotificationPort.class);
    }

    private GoogleAuthenticationService service(List<String> domains) {
        return new GoogleAuthenticationService(
                userRepository, publisher, groupRepository, notificationPort, domains, CLOCK);
    }

    private static GoogleIdentity identity(String email) {
        return new GoogleIdentity(email, "Ada", "Lovelace", true, "sub-1");
    }

    private static User user(String email, UserStatus status) {
        return new User(10L, email, "Ada", "Lovelace", status, null,
                Instant.parse("2026-01-01T00:00:00Z"), null, null);
    }

    private void stubSaveEchoesWithNextVersion() {
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            return new User(
                    saved.id(),
                    saved.email(),
                    saved.firstName(),
                    saved.lastName(),
                    saved.status(),
                    saved.groupId(),
                    saved.createdAt(),
                    saved.approvedAt(),
                    saved.lastAccessAt(),
                    saved.version() + 1);
        });
    }

    @Test
    void approvedUserCompletesLoginUpdatesLastAccessAndPublishesSuccessEvent() {
        User approved = user("ada@gmail.com", UserStatus.APPROVED);
        when(userRepository.findByEmail("ada@gmail.com")).thenReturn(Optional.of(approved));
        stubSaveEchoesWithNextVersion();

        User result = service(List.of("gmail.com")).login(identity("ada@gmail.com"), INFO);

        assertThat(result.lastAccessAt()).isEqualTo(NOW);
        assertThat(result.version()).isEqualTo(1);
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().lastAccessAt()).isEqualTo(NOW);
        assertThat(saved.getValue().version()).isZero();
        ArgumentCaptor<AccessEvent> event = ArgumentCaptor.forClass(AccessEvent.class);
        verify(publisher).publish(event.capture());
        assertThat(event.getValue().email()).isEqualTo("ada@gmail.com");
        assertThat(event.getValue().outcome()).isEqualTo(AccessEventOutcome.SUCCESS);
        assertThat(event.getValue().reason()).isNull();
        assertThat(event.getValue().occurredAt()).isEqualTo(NOW);
        assertThat(event.getValue().ip()).isEqualTo("203.0.113.5");
        assertThat(event.getValue().userAgent()).isEqualTo("TestAgent/1.0");
        InOrder order = inOrder(userRepository, publisher);
        order.verify(userRepository).save(any(User.class));
        order.verify(publisher).publish(any(AccessEvent.class));
    }

    @Test
    void approvedUserWithEmptyNamesCompletesNamesFromGoogleAndLastAccessInSingleSave() {
        User admin = new User(10L, "admin@gmail.com", "", "", UserStatus.APPROVED,
                null, Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-02T00:00:00Z"),
                null, 2);
        when(userRepository.findByEmail("admin@gmail.com")).thenReturn(Optional.of(admin));
        stubSaveEchoesWithNextVersion();

        User result = service(List.of("gmail.com")).login(
                new GoogleIdentity("admin@gmail.com", " Ada ", " Lovelace ", true, "sub-9"),
                INFO);

        assertThat(result.firstName()).isEqualTo("Ada");
        assertThat(result.lastName()).isEqualTo("Lovelace");
        assertThat(result.lastAccessAt()).isEqualTo(NOW);
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository, org.mockito.Mockito.times(1)).save(saved.capture());
        assertThat(saved.getValue().firstName()).isEqualTo("Ada");
        assertThat(saved.getValue().lastName()).isEqualTo("Lovelace");
        assertThat(saved.getValue().lastAccessAt()).isEqualTo(NOW);
        assertThat(saved.getValue().version()).isEqualTo(2);
        verify(publisher).publish(any(AccessEvent.class));
    }

    @Test
    void approvedUserWithInformedNamesDoesNotOverwriteThemFromGoogle() {
        User approved = user("ada@gmail.com", UserStatus.APPROVED);
        when(userRepository.findByEmail("ada@gmail.com")).thenReturn(Optional.of(approved));
        stubSaveEchoesWithNextVersion();

        User result = service(List.of("gmail.com")).login(
                new GoogleIdentity("ada@gmail.com", "Other", "Name", true, "sub-10"), INFO);

        assertThat(result.firstName()).isEqualTo("Ada");
        assertThat(result.lastName()).isEqualTo("Lovelace");
        assertThat(result.lastAccessAt()).isEqualTo(NOW);
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().firstName()).isEqualTo("Ada");
        assertThat(saved.getValue().lastName()).isEqualTo("Lovelace");
    }

    @Test
    void nonApprovedUserWithEmptyNamesIsDeniedWithoutCompletingOrSaving() {
        User pending = new User(10L, "pending@gmail.com", "", "", UserStatus.PENDING,
                null, Instant.parse("2026-01-01T00:00:00Z"), null, null);
        when(userRepository.findByEmail("pending@gmail.com")).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service(List.of("gmail.com")).login(
                new GoogleIdentity("pending@gmail.com", "Ada", "Lovelace", true, "sub-11"),
                INFO))
                .isInstanceOf(AuthAccessDeniedException.class)
                .extracting(ex -> ((AuthAccessDeniedException) ex).reason())
                .isEqualTo(AccessDenialReason.USER_PENDING);
        verify(userRepository, never()).save(any());
    }

    @Test
    void approvedUserLoginSucceedsEvenWhenPublisherFails() {
        User approved = user("ada@gmail.com", UserStatus.APPROVED);
        when(userRepository.findByEmail("ada@gmail.com")).thenReturn(Optional.of(approved));
        stubSaveEchoesWithNextVersion();
        org.mockito.Mockito.doThrow(new RuntimeException("log store down"))
                .when(publisher).publish(any());

        User result = service(List.of("gmail.com")).login(identity("ada@gmail.com"), INFO);

        assertThat(result.lastAccessAt()).isEqualTo(NOW);
        verify(userRepository).save(any(User.class));
        verify(publisher).publish(any(AccessEvent.class));
    }

    @Test
    void approvedUserLoginWithNullRequestInfoLeavesNetworkFieldsNull() {
        User approved = user("ada@gmail.com", UserStatus.APPROVED);
        when(userRepository.findByEmail("ada@gmail.com")).thenReturn(Optional.of(approved));
        stubSaveEchoesWithNextVersion();

        service(List.of("gmail.com")).login(identity("ada@gmail.com"), null);

        ArgumentCaptor<AccessEvent> event = ArgumentCaptor.forClass(AccessEvent.class);
        verify(publisher).publish(event.capture());
        assertThat(event.getValue().ip()).isNull();
        assertThat(event.getValue().userAgent()).isNull();
    }

    @Test
    void newUserIsSavedAsPendingBeforeDenial() {
        when(userRepository.findByEmail("new@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service(List.of("gmail.com")).login(
                new GoogleIdentity(" New@Gmail.com ", " Ada ", " Lovelace ", true, "sub-2"),
                INFO))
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
        assertThat(event.getValue().ip()).isEqualTo("203.0.113.5");
        assertThat(event.getValue().userAgent()).isEqualTo("TestAgent/1.0");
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
        assertThatThrownBy(() -> service(List.of("gmail.com")).login(null, INFO))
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
        stubSaveEchoesWithNextVersion();

        User result = service(List.of(" Example.COM ", "example.com", "OTHER.org"))
                .login(identity(" Ada@EXAMPLE.com "), INFO);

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
        assertThatThrownBy(() -> service(List.of()).login(identity("ada@gmail.com"), INFO))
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

    @Test
    void deniedLoginSucceedsEvenWhenPublisherFails() {
        org.mockito.Mockito.doThrow(new RuntimeException("log store down"))
                .when(publisher).publish(any());

        assertThatThrownBy(() -> service(List.of("gmail.com"))
                .login(identity("ada@example.com"), INFO))
                .isInstanceOf(AuthAccessDeniedException.class)
                .extracting(ex -> ((AuthAccessDeniedException) ex).reason())
                .isEqualTo(AccessDenialReason.DOMAIN_NOT_ALLOWED);
    }

    @Test
    void newPendingUserNotifiesRootAdminsAfterBeingSaved() {
        Group root = new Group(3L, "Root", "root", null, NOW, 0);
        User admin = user("admin@example.com", UserStatus.APPROVED);
        when(userRepository.findByEmail("new@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(groupRepository.findRoot()).thenReturn(Optional.of(root));
        when(userRepository.findApprovedAdminsForModuleInGroup("users", 3L))
                .thenReturn(List.of(admin));

        assertDenied(identity("new@gmail.com"), AccessDenialReason.USER_PENDING, "new@gmail.com");

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        ArgumentCaptor<User> notified = ArgumentCaptor.forClass(User.class);
        verify(notificationPort)
                .sendPendingUserNotice(notified.capture(), org.mockito.ArgumentMatchers.eq(
                        List.of(admin)));
        assertThat(notified.getValue().email()).isEqualTo("new@gmail.com");
        assertThat(notified.getValue().status()).isEqualTo(UserStatus.PENDING);
    }

    @Test
    void newPendingUserSkipsNoticeWithoutRootOrAdmins() {
        when(userRepository.findByEmail("new@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(groupRepository.findRoot()).thenReturn(Optional.empty());

        assertDenied(identity("new@gmail.com"), AccessDenialReason.USER_PENDING, "new@gmail.com");
        org.mockito.Mockito.clearInvocations(publisher);

        when(userRepository.findByEmail("new2@gmail.com")).thenReturn(Optional.empty());
        when(groupRepository.findRoot()).thenReturn(Optional.of(
                new Group(3L, "Root", "root", null, NOW, 0)));
        when(userRepository.findApprovedAdminsForModuleInGroup("users", 3L))
                .thenReturn(List.of());

        assertDenied(identity("new2@gmail.com"), AccessDenialReason.USER_PENDING, "new2@gmail.com");
        verifyNoInteractions(notificationPort);
    }

    @Test
    void newPendingUserSwallowsNotificationAndRecipientResolutionFailures() {
        when(userRepository.findByEmail("new@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(groupRepository.findRoot()).thenThrow(new RuntimeException("db down"));

        assertDenied(identity("new@gmail.com"), AccessDenialReason.USER_PENDING, "new@gmail.com");
        org.mockito.Mockito.clearInvocations(publisher);

        Group root = new Group(3L, "Root", "root", null, NOW, 0);
        User admin = user("admin@example.com", UserStatus.APPROVED);
        when(userRepository.findByEmail("new2@gmail.com")).thenReturn(Optional.empty());
        org.mockito.Mockito.doReturn(Optional.of(root)).when(groupRepository).findRoot();
        when(userRepository.findApprovedAdminsForModuleInGroup("users", 3L))
                .thenReturn(List.of(admin));
        org.mockito.Mockito.doThrow(new RuntimeException("smtp down"))
                .when(notificationPort).sendPendingUserNotice(any(), any());

        assertDenied(identity("new2@gmail.com"), AccessDenialReason.USER_PENDING, "new2@gmail.com");
    }

    private void assertDenied(GoogleIdentity identity, AccessDenialReason expected) {
        assertDenied(identity, expected, identity.email().trim().toLowerCase());
    }

    private void assertDenied(GoogleIdentity identity, AccessDenialReason expected, String email) {
        assertThatThrownBy(() -> service(List.of("gmail.com")).login(identity, INFO))
                .isInstanceOf(AuthAccessDeniedException.class)
                .extracting(ex -> ((AuthAccessDeniedException) ex).reason())
                .isEqualTo(expected);
        ArgumentCaptor<AccessEvent> event = ArgumentCaptor.forClass(AccessEvent.class);
        verify(publisher).publish(event.capture());
        assertThat(event.getValue().email()).isEqualTo(email);
        assertThat(event.getValue().outcome()).isEqualTo(AccessEventOutcome.DENIED);
        assertThat(event.getValue().reason()).isEqualTo(expected);
        assertThat(event.getValue().occurredAt()).isEqualTo(NOW);
        assertThat(event.getValue().ip()).isEqualTo("203.0.113.5");
        assertThat(event.getValue().userAgent()).isEqualTo("TestAgent/1.0");
    }
}
