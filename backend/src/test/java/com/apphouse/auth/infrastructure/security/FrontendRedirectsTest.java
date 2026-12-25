package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.auth.domain.model.AccessDenialReason;
import org.junit.jupiter.api.Test;

class FrontendRedirectsTest {

    private final FrontendRedirects redirects = new FrontendRedirects("http://localhost:4200");

    @Test
    void successUrlIsConfiguredBase() {
        assertThat(redirects.successUrl()).isEqualTo("http://localhost:4200");
    }

    @Test
    void deniedUrlMapsEachReasonToClosedCode() {
        assertThat(redirects.deniedUrl(AccessDenialReason.USER_PENDING))
                .isEqualTo("http://localhost:4200/login?error=PENDING");
        assertThat(redirects.deniedUrl(AccessDenialReason.USER_REJECTED))
                .isEqualTo("http://localhost:4200/login?error=REJECTED");
        assertThat(redirects.deniedUrl(AccessDenialReason.USER_DISABLED))
                .isEqualTo("http://localhost:4200/login?error=DISABLED");
        assertThat(redirects.deniedUrl(AccessDenialReason.DOMAIN_NOT_ALLOWED))
                .isEqualTo("http://localhost:4200/login?error=DOMAIN_NOT_ALLOWED");
        assertThat(redirects.deniedUrl(AccessDenialReason.EMAIL_NOT_VERIFIED))
                .isEqualTo("http://localhost:4200/login?error=EMAIL_NOT_VERIFIED");
        assertThat(redirects.deniedUrl(AccessDenialReason.PROFILE_INCOMPLETE))
                .isEqualTo("http://localhost:4200/login?error=ERROR");
        assertThat(redirects.deniedUrl(null))
                .isEqualTo("http://localhost:4200/login?error=ERROR");
    }

    @Test
    void errorUrlIsFixedErrorCode() {
        assertThat(redirects.errorUrl()).isEqualTo("http://localhost:4200/login?error=ERROR");
    }
}
