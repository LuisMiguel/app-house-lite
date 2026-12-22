package com.apphouse.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apphouse.auth.domain.model.AccessDenialReason;
import com.apphouse.auth.domain.model.AuthAccessDeniedException;
import com.apphouse.auth.domain.model.CurrentUser;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.users.domain.model.InvalidEmailException;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthMeServiceTest {

    private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");

    private UserRepository userRepository;
    private GroupRepository groupRepository;
    private AuthMeService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        groupRepository = mock(GroupRepository.class);
        service = new AuthMeService(userRepository, groupRepository);
    }

    private static User user(UserStatus status, Long groupId) {
        return new User(1L, "ada@gmail.com", "Ada", "Lovelace", status, groupId,
                CREATED_AT, null, null);
    }

    @Test
    void approvedUserWithGroupReturnsCurrentUserWithGroup() {
        when(userRepository.findByEmail("ada@gmail.com"))
                .thenReturn(Optional.of(user(UserStatus.APPROVED, 7L)));
        when(groupRepository.findById(7L))
                .thenReturn(Optional.of(new Group(7L, "Root", "Root group", null, CREATED_AT)));

        CurrentUser current = service.currentUser("ADA@Gmail.com");

        assertThat(current).isEqualTo(new CurrentUser(
                "ada@gmail.com", "Ada", "Lovelace", 7L, "Root", 0, 0));
    }

    @Test
    void propagatesUserAndGroupVersions() {
        when(userRepository.findByEmail("ada@gmail.com"))
                .thenReturn(Optional.of(new User(1L, "ada@gmail.com", "Ada", "Lovelace",
                        UserStatus.APPROVED, 7L, CREATED_AT, null, null, 2)));
        when(groupRepository.findById(7L))
                .thenReturn(Optional.of(
                        new Group(7L, "Root", "Root group", null, CREATED_AT, 5)));

        CurrentUser current = service.currentUser("ada@gmail.com");

        assertThat(current.version()).isEqualTo(2);
        assertThat(current.groupVersion()).isEqualTo(5);
    }

    @Test
    void approvedUserWithoutGroupReturnsNullGroup() {
        when(userRepository.findByEmail("ada@gmail.com"))
                .thenReturn(Optional.of(user(UserStatus.APPROVED, null)));

        CurrentUser current = service.currentUser("ada@gmail.com");

        assertThat(current.groupId()).isNull();
        assertThat(current.groupName()).isNull();
        verifyNoInteractions(groupRepository);
    }

    @Test
    void approvedUserWhoseGroupNoLongerExistsReturnsNullGroup() {
        when(userRepository.findByEmail("ada@gmail.com"))
                .thenReturn(Optional.of(user(UserStatus.APPROVED, 99L)));
        when(groupRepository.findById(99L)).thenReturn(Optional.empty());

        CurrentUser current = service.currentUser("ada@gmail.com");

        assertThat(current.groupId()).isNull();
        assertThat(current.groupName()).isNull();
    }

    @Test
    void pendingUserIsDenied() {
        when(userRepository.findByEmail("ada@gmail.com"))
                .thenReturn(Optional.of(user(UserStatus.PENDING, null)));

        assertDenied("ada@gmail.com", AccessDenialReason.USER_PENDING);
        verify(groupRepository, never()).findById(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void rejectedUserIsDenied() {
        when(userRepository.findByEmail("ada@gmail.com"))
                .thenReturn(Optional.of(user(UserStatus.REJECTED, null)));

        assertDenied("ada@gmail.com", AccessDenialReason.USER_REJECTED);
    }

    @Test
    void disabledUserIsDenied() {
        when(userRepository.findByEmail("ada@gmail.com"))
                .thenReturn(Optional.of(user(UserStatus.DISABLED, null)));

        assertDenied("ada@gmail.com", AccessDenialReason.USER_DISABLED);
    }

    @Test
    void missingUserIsDenied() {
        when(userRepository.findByEmail("missing@gmail.com")).thenReturn(Optional.empty());

        assertDenied("missing@gmail.com", AccessDenialReason.USER_PENDING);
    }

    @Test
    void nullBlankOrInvalidEmailIsDeniedWithoutQueryingGroup() {
        assertDenied(null, AccessDenialReason.USER_PENDING);
        assertDenied("   ", AccessDenialReason.USER_PENDING);

        when(userRepository.findByEmail("bad")).thenThrow(new InvalidEmailException("bad"));
        assertDenied("bad", AccessDenialReason.USER_PENDING);
        verifyNoInteractions(groupRepository);
    }

    private void assertDenied(String email, AccessDenialReason reason) {
        assertThatThrownBy(() -> service.currentUser(email))
                .isInstanceOf(AuthAccessDeniedException.class)
                .extracting(ex -> ((AuthAccessDeniedException) ex).reason())
                .isEqualTo(reason);
    }
}
