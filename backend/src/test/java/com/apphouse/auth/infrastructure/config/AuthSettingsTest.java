package com.apphouse.auth.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class AuthSettingsTest {

    @Test
    void normalizesDomainsAndRedirectUri() {
        AuthSettings settings = AuthSettings.from(
                " Gmail.COM , , googlemail.com, gmail.com ", " /home ");

        assertThat(settings.allowedEmailDomains())
                .containsExactly("gmail.com", "googlemail.com");
        assertThat(settings.successRedirectUri()).isEqualTo("/home");
    }

    @Test
    void defaultsRedirectToRootWhenBlank() {
        assertThat(AuthSettings.from("gmail.com", null).successRedirectUri()).isEqualTo("/");
        assertThat(AuthSettings.from("gmail.com", "   ").successRedirectUri()).isEqualTo("/");
    }

    @Test
    void failsWhenNoDomainRemains() {
        assertThatThrownBy(() -> AuthSettings.from(" , ,", "/"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.auth.allowed-email-domains");
        assertThatThrownBy(() -> AuthSettings.from(null, "/"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.auth.allowed-email-domains");
    }

    @Test
    void exposesImmutableDomainList() {
        AuthSettings settings = AuthSettings.from("gmail.com", "/");
        List<String> domains = settings.allowedEmailDomains();

        assertThatThrownBy(() -> domains.add("example.com"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
