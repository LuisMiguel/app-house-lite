package com.apphouse.auth.infrastructure.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Utilidades para caducar la cookie de sesión {@code JSESSIONID} en respuestas de logout y login
 * denegado/fallido.
 */
final class SessionCookie {

    static final String JSESSIONID = "JSESSIONID";

    private SessionCookie() {
    }

    static void expire(HttpServletRequest request, HttpServletResponse response) {
        Cookie cookie = new Cookie(JSESSIONID, "");
        String contextPath = request.getContextPath();
        cookie.setPath(contextPath == null || contextPath.isEmpty() ? "/" : contextPath);
        cookie.setMaxAge(0);
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
    }
}
