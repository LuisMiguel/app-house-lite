package com.apphouse.mailbox.infrastructure.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.mailbox.domain.model.OAuthState;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class HttpSessionOAuthStateStoreTest {

    private static final Instant T0 = Instant.parse("2026-12-25T10:00:00Z");
    private static final Duration TTL = Duration.ofMinutes(10);

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void createStateStoresRandomUrlSafeStateAndConsumesOnce() {
        MockHttpServletRequest request = bindRequest(new MockHttpSession());
        HttpSessionOAuthStateStore store = new HttpSessionOAuthStateStore(TTL, fixed(T0));

        String state = store.createState(10L, 20L);

        assertThat(state).matches("^[A-Za-z0-9_-]{43}$");
        String secondState = store.createState(10L, 20L);
        assertThat(secondState).isNotEqualTo(state);
        Optional<OAuthState> consumed = store.consumeState(state);
        assertThat(consumed).contains(new OAuthState(10L, 20L));
        assertThat(store.consumeState(state)).isEmpty();
        assertThat(store.consumeState(secondState)).contains(new OAuthState(10L, 20L));
        assertThat(request.getSession(false).getAttribute(
                HttpSessionOAuthStateStore.SESSION_ATTRIBUTE)).isNull();
    }

    @Test
    void consumeStateInAnotherSessionOrWithoutSessionReturnsEmpty() {
        MockHttpSession first = new MockHttpSession();
        bindRequest(first);
        HttpSessionOAuthStateStore store = new HttpSessionOAuthStateStore(TTL, fixed(T0));
        String state = store.createState(10L, 20L);

        bindRequest(new MockHttpSession());
        assertThat(store.consumeState(state)).isEmpty();

        MockHttpServletRequest noSessionRequest = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(noSessionRequest));
        assertThat(store.consumeState(state)).isEmpty();

        bindRequest(first);
        assertThat(store.consumeState(state)).contains(new OAuthState(10L, 20L));
    }

    @Test
    void expiredStateIsConsumedAndRejected() {
        MockHttpSession session = new MockHttpSession();
        bindRequest(session);
        new HttpSessionOAuthStateStore(TTL, fixed(T0)).createState(10L, 20L);
        String state = null;
        Map<?, ?> stored = (Map<?, ?>) session.getAttribute(
                HttpSessionOAuthStateStore.SESSION_ATTRIBUTE);
        state = (String) stored.keySet().iterator().next();

        HttpSessionOAuthStateStore later =
                new HttpSessionOAuthStateStore(TTL, fixed(T0.plus(TTL).plusSeconds(1)));

        assertThat(later.consumeState(state)).isEmpty();
        assertThat(session.getAttribute(HttpSessionOAuthStateStore.SESSION_ATTRIBUTE)).isNull();
    }

    @Test
    void createStatePrunesExpiredAndEvictsOldestBeyondFiveEntries() {
        MockHttpSession session = new MockHttpSession();
        bindRequest(session);
        MutableClock clock = new MutableClock(T0);
        HttpSessionOAuthStateStore store = new HttpSessionOAuthStateStore(TTL, clock);
        String expired = store.createState(1L, 1L);
        clock.set(T0.plus(Duration.ofMinutes(11)));
        String second = store.createState(2L, 2L);

        assertThat(store.consumeState(expired)).isEmpty();
        assertThat(store.consumeState(second)).contains(new OAuthState(2L, 2L));

        MockHttpSession limitedSession = new MockHttpSession();
        bindRequest(limitedSession);
        MutableClock stableClock = new MutableClock(T0.plus(Duration.ofMinutes(12)));
        HttpSessionOAuthStateStore limited =
                new HttpSessionOAuthStateStore(TTL, stableClock);
        String first = limited.createState(1L, 1L);
        String secondNew = limited.createState(2L, 2L);
        String third = limited.createState(3L, 3L);
        String fourth = limited.createState(4L, 4L);
        String fifth = limited.createState(5L, 5L);
        String sixth = limited.createState(6L, 6L);

        assertThat(limited.consumeState(first)).isEmpty();
        assertThat(limited.consumeState(secondNew)).contains(new OAuthState(2L, 2L));
        assertThat(limited.consumeState(third)).contains(new OAuthState(3L, 3L));
        assertThat(limited.consumeState(fourth)).contains(new OAuthState(4L, 4L));
        assertThat(limited.consumeState(fifth)).contains(new OAuthState(5L, 5L));
        assertThat(limited.consumeState(sixth)).contains(new OAuthState(6L, 6L));
    }

    @Test
    void consumeRejectsNullBlankAndMissingRequestContext() {
        HttpSessionOAuthStateStore store = new HttpSessionOAuthStateStore(TTL, fixed(T0));
        RequestContextHolder.resetRequestAttributes();

        assertThat(store.consumeState(null)).isEmpty();
        assertThat(store.consumeState("  ")).isEmpty();
        assertThat(store.consumeState("unknown")).isEmpty();
    }

    @Test
    void createStateRequiresRequestContextAndIdentifiers() {
        HttpSessionOAuthStateStore store = new HttpSessionOAuthStateStore(TTL, fixed(T0));

        assertThatThrownBy(() -> store.createState(10L, 20L))
                .isInstanceOf(IllegalStateException.class);
        bindRequest(new MockHttpSession());
        assertThatThrownBy(() -> store.createState(null, 20L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> store.createState(10L, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidConstructorArguments() {
        assertThatThrownBy(() -> new HttpSessionOAuthStateStore(null, fixed(T0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpSessionOAuthStateStore(
                Duration.ZERO, fixed(T0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpSessionOAuthStateStore(
                Duration.ofSeconds(-1), fixed(T0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpSessionOAuthStateStore(TTL, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void consumePrunesExpiredEntriesButKeepsValidOnes() {
        MockHttpSession session = new MockHttpSession();
        bindRequest(session);
        MutableClock clock = new MutableClock(T0);
        HttpSessionOAuthStateStore store = new HttpSessionOAuthStateStore(TTL, clock);
        String first = store.createState(1L, 1L);
        clock.set(T0.plus(Duration.ofMinutes(5)));
        String second = store.createState(2L, 2L);
        clock.set(T0.plus(Duration.ofMinutes(11)));

        Optional<OAuthState> secondResult = store.consumeState(second);
        Optional<OAuthState> firstResult = store.consumeState(first);

        assertThat(secondResult).contains(new OAuthState(2L, 2L));
        assertThat(firstResult).isEmpty();
    }

    @Test
    void serializedStateMapKeepsAccountActorExpiryAndSingleUse() throws Exception {
        MockHttpSession original = new MockHttpSession();
        bindRequest(original);
        HttpSessionOAuthStateStore store = new HttpSessionOAuthStateStore(TTL, fixed(T0));
        String state = store.createState(10L, 20L);
        Map<?, ?> sessionMap = (Map<?, ?>) original.getAttribute(
                HttpSessionOAuthStateStore.SESSION_ATTRIBUTE);
        assertThat(sessionMap.containsKey(state)).isTrue();

        Map<?, ?> restored = roundTrip(sessionMap);
        assertThat(Serializable.class.isAssignableFrom(
                restored.get(state).getClass())).isTrue();

        MockHttpSession restoredSession = new MockHttpSession();
        restoredSession.setAttribute(HttpSessionOAuthStateStore.SESSION_ATTRIBUTE, restored);
        bindRequest(restoredSession);

        assertThat(store.consumeState(state)).contains(new OAuthState(10L, 20L));
        assertThat(store.consumeState(state)).isEmpty();
        assertThat(restoredSession.getAttribute(HttpSessionOAuthStateStore.SESSION_ATTRIBUTE))
                .isNull();
    }

    @Test
    void deserializedExpiredStateIsRejectedAndRemoved() throws Exception {
        MockHttpSession original = new MockHttpSession();
        bindRequest(original);
        HttpSessionOAuthStateStore store = new HttpSessionOAuthStateStore(TTL, fixed(T0));
        String state = store.createState(10L, 20L);
        Map<?, ?> sessionMap = (Map<?, ?>) original.getAttribute(
                HttpSessionOAuthStateStore.SESSION_ATTRIBUTE);

        MockHttpSession restoredSession = new MockHttpSession();
        restoredSession.setAttribute(
                HttpSessionOAuthStateStore.SESSION_ATTRIBUTE, roundTrip(sessionMap));
        bindRequest(restoredSession);
        HttpSessionOAuthStateStore later =
                new HttpSessionOAuthStateStore(TTL, fixed(T0.plus(TTL).plusSeconds(1)));

        assertThat(later.consumeState(state)).isEmpty();
        assertThat(restoredSession.getAttribute(HttpSessionOAuthStateStore.SESSION_ATTRIBUTE))
                .isNull();
    }

    private static Map<?, ?> roundTrip(Map<?, ?> source) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(buffer)) {
            output.writeObject(source);
        }
        try (ObjectInputStream input =
                new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
            return (Map<?, ?>) input.readObject();
        }
    }

    private static MockHttpServletRequest bindRequest(MockHttpSession session) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return request;
    }

    private static Clock fixed(Instant instant) {
        return Clock.fixed(instant, ZoneOffset.UTC);
    }

    private static final class MutableClock extends Clock {

        private Instant current;

        private MutableClock(Instant current) {
            this.current = current;
        }

        private void set(Instant next) {
            this.current = next;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
