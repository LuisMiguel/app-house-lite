package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserRepository;
import jakarta.servlet.FilterChain;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerExceptionResolver;

class ApprovedUserFilterTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    private final UserRepository userRepository = mock(UserRepository.class);
    private final HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
    private final ApprovedUserFilter filter = new ApprovedUserFilter(userRepository, resolver);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void skipsPublicPathsEvenWhenAuthenticatedUserIsNotApproved() throws Exception {
        authenticate("pending@example.com");
        FilterChain chain = mock(FilterChain.class);
        for (String path : List.of(
                "/api/v1/ping",
                "/oauth2/authorization/google",
                "/login/oauth2/code/google",
                "/actuator/health",
                "/actuator/health/liveness",
                "/error",
                "/v3/api-docs",
                "/swagger-ui/index.html")) {
            MockHttpServletRequest request = request(path);
            MockHttpServletResponse response = new MockHttpServletResponse();

            filter.doFilter(request, response, chain);
        }

        verifyNoInteractions(userRepository, resolver);
        verify(chain, org.mockito.Mockito.times(8)).doFilter(any(), any());
    }

    @Test
    void skipsRequestsWithoutAuthenticationOrWithAnonymousToken() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        filter.doFilter(request("/api/v1/users"), new MockHttpServletResponse(), chain);

        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        filter.doFilter(request("/api/v1/users"), new MockHttpServletResponse(), chain);

        verifyNoInteractions(userRepository, resolver);
        verify(chain, org.mockito.Mockito.times(2)).doFilter(any(), any());
    }

    @Test
    void allowsApprovedUserAndNormalizesEmail() throws Exception {
        authenticate("  Admin@Example.COM ");
        given(userRepository.findByEmail("admin@example.com"))
                .willReturn(Optional.of(user("admin@example.com", UserStatus.APPROVED)));
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request("/api/v1/users"), new MockHttpServletResponse(), chain);

        verify(chain).doFilter(any(), any());
        verifyNoInteractions(resolver);
    }

    @Test
    void blocksUnknownInvalidOrNonApprovedUsersWithInsufficientAuthentication() throws Exception {
        given(userRepository.findByEmail("pending@example.com"))
                .willReturn(Optional.of(user("pending@example.com", UserStatus.PENDING)));
        given(userRepository.findByEmail("rejected@example.com"))
                .willReturn(Optional.of(user("rejected@example.com", UserStatus.REJECTED)));
        given(userRepository.findByEmail("disabled@example.com"))
                .willReturn(Optional.of(user("disabled@example.com", UserStatus.DISABLED)));
        given(userRepository.findByEmail("missing@example.com")).willReturn(Optional.empty());

        for (String principal : List.of(
                "pending@example.com",
                "rejected@example.com",
                "disabled@example.com",
                "missing@example.com",
                "not-an-email",
                "  ")) {
            SecurityContextHolder.clearContext();
            authenticate(principal);
            FilterChain chain = mock(FilterChain.class);
            MockHttpServletRequest request = request("/api/v1/auth/me");
            MockHttpServletResponse response = new MockHttpServletResponse();

            filter.doFilter(request, response, chain);

            ArgumentCaptor<Exception> captor = ArgumentCaptor.forClass(Exception.class);
            verify(resolver).resolveException(
                    org.mockito.ArgumentMatchers.eq(request),
                    org.mockito.ArgumentMatchers.eq(response),
                    isNull(),
                    captor.capture());
            assertThat(captor.getValue()).isInstanceOf(InsufficientAuthenticationException.class);
            assertThat(SecurityContextHolder.getContext().getAuthentication().getName())
                    .isEqualTo(principal);
            verify(chain, never()).doFilter(any(), any());
        }
    }

    @Test
    void publicPathMatcherRejectsNullAndNonPublicPaths() {
        assertThat(ApprovedUserFilter.isPublicPath(null)).isFalse();
        assertThat(ApprovedUserFilter.isPublicPath("/api/v1/users")).isFalse();
        assertThat(ApprovedUserFilter.isPublicPath("/api/v1/ping")).isTrue();
        assertThat(ApprovedUserFilter.isPublicPath("/actuator/health/readiness")).isTrue();
    }

    private static void authenticate(String principal) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));
    }

    private static MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setRequestURI(path);
        return request;
    }

    private static User user(String email, UserStatus status) {
        return new User(1L, email, "Ada", "Lovelace", status, null, NOW,
                status == UserStatus.APPROVED ? NOW : null, null, 0);
    }
}
