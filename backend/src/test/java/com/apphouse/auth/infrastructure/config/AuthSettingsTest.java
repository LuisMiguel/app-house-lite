package com.apphouse.auth.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class AuthSettingsTest {

    @Test
    void normalizesDomainsAndFrontendUrl() {
        AuthSettings settings = AuthSettings.from(
                " Gmail.COM , , googlemail.com, gmail.com ",
                "  http://localhost:4200///  ");

        assertThat(settings.allowedEmailDomains())
                .containsExactly("gmail.com", "googlemail.com");
        assertThat(settings.frontendUrl()).isEqualTo("http://localhost:4200");
    }

    @Test
    void acceptsHttpsAndPathWithoutTrailingSlash() {
        AuthSettings settings = AuthSettings.from(
                "gmail.com", "https://app.example.com/base/");

        assertThat(settings.frontendUrl()).isEqualTo("https://app.example.com/base");
    }

    @Test
    void failsWhenFrontendUrlIsMissingOrBlank() {
        assertThatThrownBy(() -> AuthSettings.from("gmail.com", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_FRONTEND_URL")
                .hasMessageContaining("app.auth.frontend-url");
        assertThatThrownBy(() -> AuthSettings.from("gmail.com", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_FRONTEND_URL")
                .hasMessageContaining("app.auth.frontend-url");
        assertThatThrownBy(() -> AuthSettings.from("gmail.com", "   "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_FRONTEND_URL")
                .hasMessageContaining("app.auth.frontend-url");
    }

    @Test
    void rejectsInvalidFrontendUrls() {
        List<String> invalidUrls = List.of(
                "ftp://app.example.com",
                "//app.example.com",
                "http://",
                "http://" + "user" + ":" + "secret@app.example.com",
                "http://app.example.com?redirect=evil",
                "http://app.example.com/#fragment",
                "not a url",
                "/relative");
        for (String invalidUrl : invalidUrls) {
            assertThatThrownBy(() -> AuthSettings.from("gmail.com", invalidUrl))
                    .as("URL inválida %s", invalidUrl)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("APP_FRONTEND_URL")
                    .hasMessageContaining("app.auth.frontend-url");
        }
    }

    @Test
    void failsWhenNoDomainRemains() {
        assertThatThrownBy(() -> AuthSettings.from(" , ,", "http://localhost:4200"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.auth.allowed-email-domains");
        assertThatThrownBy(() -> AuthSettings.from(null, "http://localhost:4200"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.auth.allowed-email-domains");
    }

    @Test
    void exposesImmutableDomainList() {
        AuthSettings settings = AuthSettings.from("gmail.com", "http://localhost:4200");
        List<String> domains = settings.allowedEmailDomains();

        assertThatThrownBy(() -> domains.add("example.com"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
