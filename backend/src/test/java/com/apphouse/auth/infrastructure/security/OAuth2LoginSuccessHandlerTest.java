package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apphouse.auth.domain.model.AccessDenialReason;
import com.apphouse.auth.domain.model.AuthAccessDeniedException;
import com.apphouse.auth.domain.model.ClientRequestInfo;
import com.apphouse.auth.domain.model.GoogleIdentity;
import com.apphouse.auth.domain.port.in.GoogleAuthenticationUseCase;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.servlet.HandlerExceptionResolver;

class OAuth2LoginSuccessHandlerTest {

    private GoogleAuthenticationUseCase useCase;
    private HandlerExceptionResolver resolver;
    private HttpSessionSecurityContextRepository securityContextRepository;
    private OAuth2LoginSuccessHandler handler;

    @BeforeEach
    void setUp() {
        useCase = mock(GoogleAuthenticationUseCase.class);
        resolver = mock(HandlerExceptionResolver.class);
        securityContextRepository = new HttpSessionSecurityContextRepository();
        handler = new OAuth2LoginSuccessHandler(
                useCase,
                new GoogleIdentityMapper(),
                securityContextRepository,
                resolver,
                "/home");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private static Authentication oidcAuthentication() {
        OidcIdToken idToken = new OidcIdToken(
                "token",
                Instant.parse("2026-12-21T09:00:00Z"),
                Instant.parse("2026-12-21T10:00:00Z"),
                Map.of(
                        "sub", "sub-1",
                        "email", "ada@gmail.com",
                        "email_verified", true,
                        "given_name", "Ada",
                        "family_name", "Lovelace"));
        DefaultOidcUser user = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("ROLE_USER")), idToken);
        return new OAuth2AuthenticationToken(user, user.getAuthorities(), "google");
    }

    @Test
    void approvedUserSavesEmailPrincipalInSessionAndRedirects() throws Exception {
        when(useCase.login(any(), any())).thenReturn(new User(
                5L, "ada@gmail.com", "Ada", "Lovelace", UserStatus.APPROVED, null,
                Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-02T00:00:00Z"), null));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.7");
        request.addHeader("User-Agent", "TestAgent/2.0");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, oidcAuthentication());

        ArgumentCaptor<GoogleIdentity> identity = ArgumentCaptor.forClass(GoogleIdentity.class);
        ArgumentCaptor<ClientRequestInfo> requestInfo =
                ArgumentCaptor.forClass(ClientRequestInfo.class);
        verify(useCase).login(identity.capture(), requestInfo.capture());
        assertThat(requestInfo.getValue().ip()).isEqualTo("198.51.100.7");
        assertThat(requestInfo.getValue().userAgent()).isEqualTo("TestAgent/2.0");
        assertThat(identity.getValue().email()).isEqualTo("ada@gmail.com");
        assertThat(identity.getValue().firstName()).isEqualTo("Ada");
        assertThat(identity.getValue().lastName()).isEqualTo("Lovelace");
        assertThat(identity.getValue().emailVerified()).isTrue();
        assertThat(identity.getValue().subject()).isEqualTo("sub-1");

        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getRedirectedUrl()).isEqualTo("/home");
        MockHttpSession session = (MockHttpSession) request.getSession(false);
        assertThat(session).isNotNull();
        SecurityContext saved = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(saved.getAuthentication()).isNotNull();
        assertThat(saved.getAuthentication().getName()).isEqualTo("ada@gmail.com");
        assertThat(saved.getAuthentication().getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_USER");
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName())
                .isEqualTo("ada@gmail.com");
    }

    @Test
    void oauth2UserWithoutOidcWrapperUsesAttributes() throws Exception {
        when(useCase.login(any(), any())).thenReturn(new User(
                5L, "ada@gmail.com", "Ada", "Lovelace", UserStatus.APPROVED, null,
                Instant.parse("2026-01-01T00:00:00Z"), null, null));
        DefaultOAuth2User oauth2User = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of(
                        "email", "ada@gmail.com",
                        "email_verified", "true",
                        "given_name", "Ada",
                        "family_name", "Lovelace"),
                "email");
        Authentication authentication = new OAuth2AuthenticationToken(
                oauth2User, oauth2User.getAuthorities(), "google");
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authentication);

        ArgumentCaptor<GoogleIdentity> identity = ArgumentCaptor.forClass(GoogleIdentity.class);
        verify(useCase).login(identity.capture(), any());
        assertThat(identity.getValue().emailVerified()).isTrue();
        assertThat(response.getRedirectedUrl()).isEqualTo("/home");
    }

    @Test
    void nonOAuthPrincipalIsMappedToEmptyIdentity() throws Exception {
        when(useCase.login(any(), any())).thenReturn(new User(
                5L, "ada@gmail.com", "Ada", "Lovelace", UserStatus.APPROVED, null,
                Instant.parse("2026-01-01T00:00:00Z"), null, null));
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                "plain", null, List.of());
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authentication);

        ArgumentCaptor<GoogleIdentity> identity = ArgumentCaptor.forClass(GoogleIdentity.class);
        verify(useCase).login(identity.capture(), any());
        assertThat(identity.getValue().email()).isNull();
        assertThat(identity.getValue().emailVerified()).isFalse();
    }

    @Test
    void rejectedLoginClearsContextInvalidatesSessionAndDelegates403() throws Exception {
        when(useCase.login(any(), any())).thenThrow(new AuthAccessDeniedException(AccessDenialReason.USER_PENDING));
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = (MockHttpSession) request.getSession(true);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("previous", null, List.of()));
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, oidcAuthentication());

        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(response.getRedirectedUrl()).isNull();
        ArgumentCaptor<Exception> exception = ArgumentCaptor.forClass(Exception.class);
        verify(resolver).resolveException(
                org.mockito.ArgumentMatchers.eq(request),
                org.mockito.ArgumentMatchers.eq(response),
                isNull(),
                exception.capture());
        assertThat(exception.getValue()).isInstanceOf(AccessDeniedException.class);
        assertThat(exception.getValue().getMessage()).isEqualTo("Access denied");
    }

    @Test
    void rejectedLoginWithoutSessionDoesNotFail() throws Exception {
        when(useCase.login(any(), any())).thenThrow(new AuthAccessDeniedException(AccessDenialReason.USER_PENDING));
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, oidcAuthentication());

        assertThat(request.getSession(false)).isNull();
        verify(resolver).resolveException(
                org.mockito.ArgumentMatchers.eq(request),
                org.mockito.ArgumentMatchers.eq(response),
                isNull(),
                any(AccessDeniedException.class));
    }
}
