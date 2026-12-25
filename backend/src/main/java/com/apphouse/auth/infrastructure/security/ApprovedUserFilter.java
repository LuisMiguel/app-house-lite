package com.apphouse.auth.infrastructure.security;

import com.apphouse.users.domain.model.InvalidEmailException;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import com.apphouse.users.domain.port.out.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Revalida en cada petición autenticada (no pública) que el usuario siga existiendo y en estado
 * {@code APPROVED}; si no, responde 401 uniforme a través del {@code @RestControllerAdvice} sin
 * limpiar la sesión ni el contexto de seguridad, de modo que un usuario rehabilitado recupera el
 * acceso en la siguiente petición sin nuevo login.
 */
public class ApprovedUserFilter extends OncePerRequestFilter {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final UserRepository userRepository;
    private final HandlerExceptionResolver handlerExceptionResolver;

    public ApprovedUserFilter(
            UserRepository userRepository,
            HandlerExceptionResolver handlerExceptionResolver) {
        this.userRepository = userRepository;
        this.handlerExceptionResolver = handlerExceptionResolver;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (isPublicPath(request.getRequestURI()) || !hasAuthenticatedUser()) {
            filterChain.doFilter(request, response);
            return;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!isApproved(authentication.getName())) {
            handlerExceptionResolver.resolveException(
                    request,
                    response,
                    null,
                    new InsufficientAuthenticationException(
                            "Authenticated user is not approved"));
            return;
        }
        filterChain.doFilter(request, response);
    }

    public static boolean isPublicPath(String path) {
        if (path == null) {
            return false;
        }
        for (String pattern : SecurityConfiguration.PUBLIC_PATHS) {
            if (PATH_MATCHER.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private boolean isApproved(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            return false;
        }
        try {
            String email = User.normalizeEmail(rawEmail);
            return userRepository.findByEmail(email)
                    .map(user -> user.status() == UserStatus.APPROVED)
                    .orElse(false);
        } catch (InvalidEmailException ex) {
            return false;
        }
    }
}
