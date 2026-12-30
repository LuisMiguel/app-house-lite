package com.apphouse.mailbox.infrastructure.oauth;

import com.apphouse.mailbox.domain.model.OAuthState;
import com.apphouse.mailbox.domain.port.out.OAuthStateSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Almacén del {@code state} OAuth2 en la sesión HTTP del actor. Cada {@code state} es aleatorio
 * (32 bytes de {@code SecureRandom} en Base64 URL-safe), de un solo uso, caduca según el TTL
 * configurado y se limita a 5 entradas por sesión podando antes las caducadas. Java puro de
 * dominio no ve la sesión: solo el puerto {@link OAuthStateSession}.
 */
public class HttpSessionOAuthStateStore implements OAuthStateSession {

    static final String SESSION_ATTRIBUTE = "app.mailbox.oauth.states";
    static final int MAX_ENTRIES_PER_SESSION = 5;
    private static final int STATE_BYTES = 32;

    private final Duration ttl;
    private final Clock clock;
    private final SecureRandom secureRandom;

    public HttpSessionOAuthStateStore(Duration ttl, Clock clock) {
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("OAuth state TTL must be positive");
        }
        if (clock == null) {
            throw new IllegalArgumentException("Clock must not be null");
        }
        this.ttl = ttl;
        this.clock = clock;
        this.secureRandom = new SecureRandom();
    }

    @Override
    public String createState(Long accountId, Long actorId) {
        if (accountId == null || actorId == null) {
            throw new IllegalArgumentException("accountId and actorId are required");
        }
        HttpSession session = currentRequest().getSession(true);
        Instant now = clock.instant();
        Map<String, StoredState> states = readStates(session);
        pruneExpired(states, now);
        while (states.size() >= MAX_ENTRIES_PER_SESSION) {
            String oldest = states.keySet().iterator().next();
            states.remove(oldest);
        }
        String state = generateState();
        states.put(state, new StoredState(accountId, actorId, now.plus(ttl)));
        session.setAttribute(SESSION_ATTRIBUTE, states);
        return state;
    }

    @Override
    public Optional<OAuthState> consumeState(String state) {
        if (state == null || state.isBlank()) {
            return Optional.empty();
        }
        HttpServletRequest request = currentRequestOrNull();
        if (request == null) {
            return Optional.empty();
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return Optional.empty();
        }
        Map<String, StoredState> states = readStates(session);
        Instant now = clock.instant();
        StoredState stored = states.remove(state);
        pruneExpired(states, now);
        if (states.isEmpty()) {
            session.removeAttribute(SESSION_ATTRIBUTE);
        } else {
            session.setAttribute(SESSION_ATTRIBUTE, states);
        }
        if (stored == null || stored.expiresAt().isBefore(now) || stored.expiresAt().equals(now)) {
            return Optional.empty();
        }
        return Optional.of(new OAuthState(stored.accountId(), stored.actorId()));
    }

    private String generateState() {
        byte[] bytes = new byte[STATE_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, StoredState> readStates(HttpSession session) {
        Object existing = session.getAttribute(SESSION_ATTRIBUTE);
        if (existing instanceof Map<?, ?> map) {
            return new LinkedHashMap<>((Map<String, StoredState>) map);
        }
        return new LinkedHashMap<>();
    }

    private static void pruneExpired(Map<String, StoredState> states, Instant now) {
        states.entrySet().removeIf(entry ->
                entry.getValue().expiresAt().isBefore(now) || entry.getValue().expiresAt().equals(now));
    }

    private static HttpServletRequest currentRequest() {
        HttpServletRequest request = currentRequestOrNull();
        if (request == null) {
            throw new IllegalStateException("No HTTP request context available for OAuth state");
        }
        return request;
    }

    private static HttpServletRequest currentRequestOrNull() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            return servletAttributes.getRequest();
        }
        return null;
    }

    private record StoredState(Long accountId, Long actorId, Instant expiresAt)
            implements Serializable {

        private static final long serialVersionUID = 1L;
    }
}
