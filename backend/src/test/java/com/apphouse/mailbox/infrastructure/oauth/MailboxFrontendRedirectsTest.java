package com.apphouse.mailbox.infrastructure.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.mailbox.domain.model.OAuthResult;
import org.junit.jupiter.api.Test;

class MailboxFrontendRedirectsTest {

    private final MailboxFrontendRedirects redirects =
            new MailboxFrontendRedirects("http://localhost:4200");

    @Test
    void buildsFixedRedirectForEachClosedResult() {
        assertThat(redirects.redirect(OAuthResult.CONNECTED, 12L))
                .isEqualTo("http://localhost:4200/mantenimiento/correo?result=CONNECTED&account=12");
        assertThat(redirects.redirect(OAuthResult.DENIED, 7L))
                .isEqualTo("http://localhost:4200/mantenimiento/correo?result=DENIED&account=7");
        assertThat(redirects.redirect(OAuthResult.ERROR, null))
                .isEqualTo("http://localhost:4200/mantenimiento/correo?result=ERROR&account=");
    }

    @Test
    void nullResultFallsBackToErrorAndTrimsBaseUrl() {
        MailboxFrontendRedirects padded =
                new MailboxFrontendRedirects("  https://app.example.com/base/  ");

        assertThat(padded.redirect(null, 3L))
                .isEqualTo("https://app.example.com/base//mantenimiento/correo?result=ERROR"
                        + "&account=3");
    }

    @Test
    void rejectsBlankFrontendUrl() {
        assertThatThrownBy(() -> new MailboxFrontendRedirects(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailboxFrontendRedirects("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
