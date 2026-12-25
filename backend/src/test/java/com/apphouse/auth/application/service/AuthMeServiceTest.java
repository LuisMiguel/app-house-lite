package com.apphouse.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ScopeType;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.auth.domain.model.CurrentUser;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthMeServiceTest {

    private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");

    private AuthorizationUseCase authorization;
    private GroupRepository groupRepository;
    private AuthMeService service;

    @BeforeEach
    void setUp() {
        authorization = mock(AuthorizationUseCase.class);
        groupRepository = mock(GroupRepository.class);
        service = new AuthMeService(authorization, groupRepository);
    }

    private static User user(UserStatus status, Long groupId) {
        return new User(1L, "ada@gmail.com", "Ada", "Lovelace", status, groupId,
                CREATED_AT, null, null);
    }

    private static AuthorizationContext context(User user) {
        return new AuthorizationContext(
                user, ModuleRole.NO_ACCESS, ScopeType.GLOBAL, AccessScope.empty());
    }

    @Test
    void approvedUserWithGroupReturnsCurrentUserWithGroup() {
        when(authorization.authenticate("ADA@Gmail.com"))
                .thenReturn(context(user(UserStatus.APPROVED, 7L)));
        when(groupRepository.findById(7L))
                .thenReturn(Optional.of(new Group(7L, "Root", "Root group", null, CREATED_AT)));

        CurrentUser current = service.currentUser("ADA@Gmail.com");

        assertThat(current).isEqualTo(new CurrentUser(
                "ada@gmail.com", "Ada", "Lovelace", 7L, "Root", 0, 0));
    }

    @Test
    void propagatesUserAndGroupVersions() {
        when(authorization.authenticate("ada@gmail.com"))
                .thenReturn(context(new User(1L, "ada@gmail.com", "Ada", "Lovelace",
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
        when(authorization.authenticate("ada@gmail.com"))
                .thenReturn(context(user(UserStatus.APPROVED, null)));

        CurrentUser current = service.currentUser("ada@gmail.com");

        assertThat(current.groupId()).isNull();
        assertThat(current.groupName()).isNull();
        verifyNoInteractions(groupRepository);
    }

    @Test
    void approvedUserWhoseGroupNoLongerExistsReturnsNullGroup() {
        when(authorization.authenticate("ada@gmail.com"))
                .thenReturn(context(user(UserStatus.APPROVED, 99L)));
        when(groupRepository.findById(99L)).thenReturn(Optional.empty());

        CurrentUser current = service.currentUser("ada@gmail.com");

        assertThat(current.groupId()).isNull();
        assertThat(current.groupName()).isNull();
    }

    @Test
    void nonApprovedOrMissingUserIsRejectedWithAuthenticationRequired() {
        when(authorization.authenticate("pending@gmail.com"))
                .thenThrow(new AuthenticationRequiredException("not approved"));

        assertThatThrownBy(() -> service.currentUser("pending@gmail.com"))
                .isInstanceOf(AuthenticationRequiredException.class);
        verify(groupRepository, never()).findById(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void invalidBlankOrNullEmailIsRejectedWithoutQueryingGroup() {
        when(authorization.authenticate(null))
                .thenThrow(new AuthenticationRequiredException("required"));
        when(authorization.authenticate("   "))
                .thenThrow(new AuthenticationRequiredException("required"));
        when(authorization.authenticate("bad"))
                .thenThrow(new AuthenticationRequiredException("invalid"));

        assertThatThrownBy(() -> service.currentUser(null))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.currentUser("   "))
                .isInstanceOf(AuthenticationRequiredException.class);
        assertThatThrownBy(() -> service.currentUser("bad"))
                .isInstanceOf(AuthenticationRequiredException.class);
        verifyNoInteractions(groupRepository);
    }
}
