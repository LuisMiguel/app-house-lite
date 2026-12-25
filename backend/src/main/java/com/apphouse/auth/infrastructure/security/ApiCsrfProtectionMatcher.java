package com.apphouse.auth.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Matcher de protección CSRF acotado a los métodos {@code POST}, {@code PUT}, {@code PATCH} y
 * {@code DELETE} de rutas {@code /api/v1/**}. Las peticiones {@code GET} (y los métodos seguros)
 * quedan exentas.
 */
class ApiCsrfProtectionMatcher implements RequestMatcher {

    private static final Set<String> PROTECTED_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    @Override
    public boolean matches(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        String method = request.getMethod();
        if (method == null || !PROTECTED_METHODS.contains(method.toUpperCase(Locale.ROOT))) {
            return false;
        }
        String path = pathWithinApplication(request);
        return path.startsWith("/api/v1/");
    }

    private static String pathWithinApplication(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        if (requestUri == null) {
            return "";
        }
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && requestUri.startsWith(contextPath)) {
            return requestUri.substring(contextPath.length());
        }
        return requestUri;
    }
}
