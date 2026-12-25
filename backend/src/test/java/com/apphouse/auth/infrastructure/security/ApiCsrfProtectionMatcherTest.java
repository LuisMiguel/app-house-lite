package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ApiCsrfProtectionMatcherTest {

    private final ApiCsrfProtectionMatcher matcher = new ApiCsrfProtectionMatcher();

    @Test
    void protectsMutatingMethodsUnderApiV1() {
        for (String method : new String[] {"POST", "PUT", "PATCH", "DELETE"}) {
            assertThat(matcher.matches(new MockHttpServletRequest(method, "/api/v1/auth/logout")))
                    .as("método %s", method)
                    .isTrue();
        }
        assertThat(matcher.matches(new MockHttpServletRequest("post", "/api/v1/ping"))).isTrue();
    }

    @Test
    void exemptsGetHeadOptionsTraceAndOtherPaths() {
        for (String method : new String[] {"GET", "HEAD", "OPTIONS", "TRACE"}) {
            assertThat(matcher.matches(new MockHttpServletRequest(method, "/api/v1/auth/logout")))
                    .as("método %s", method)
                    .isFalse();
        }
        assertThat(matcher.matches(new MockHttpServletRequest("POST", "/oauth2/authorization/google")))
                .isFalse();
        assertThat(matcher.matches(new MockHttpServletRequest("POST", "/login/oauth2/code/google")))
                .isFalse();
        assertThat(matcher.matches(new MockHttpServletRequest("POST", "/api/v10/other")))
                .isFalse();
        assertThat(matcher.matches(null)).isFalse();
    }

    @Test
    void stripsContextPathWhenMatching() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/ctx/api/v1/users");
        request.setContextPath("/ctx");

        assertThat(matcher.matches(request)).isTrue();
    }
}
