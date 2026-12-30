package com.apphouse.mailbox.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.GoogleOAuthException;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.model.TokenCipherException;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class MailboxAccessTokenProviderTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final String ENCRYPTED = "encrypted";
    private static final String REFRESH = "refresh-token";

    private final TokenCipher tokenCipher = mock(TokenCipher.class);
    private final GoogleOAuthPort googleOAuthPort = mock(GoogleOAuthPort.class);
    private final MailboxAccessTokenProvider provider =
            new MailboxAccessTokenProvider(tokenCipher, googleOAuthPort);

    @Test
    void returnsAccessTokenAfterDecryptingAndRefreshing() {
        given(tokenCipher.decrypt(ENCRYPTED)).willReturn(REFRESH);
        given(googleOAuthPort.refreshAccessToken(REFRESH))
                .willReturn(new OAuthTokens("access-token", null, "scope"));

        MailboxAccessTokenProvider.Result result = provider.provide(7L, account(ENCRYPTED));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.accessToken()).isEqualTo("access-token");
        assertThat(result.failure()).isNull();
    }

    @Test
    void returnsTokenUnavailableWhenAccountHasNoTokenOrDecryptFails() {
        assertThat(provider.provide(7L, null).failure())
                .isEqualTo(MailboxAccessTokenProvider.Failure.TOKEN_UNAVAILABLE);
        assertThat(provider.provide(7L, account(null)).failure())
                .isEqualTo(MailboxAccessTokenProvider.Failure.TOKEN_UNAVAILABLE);
        verifyNoInteractions(tokenCipher, googleOAuthPort);

        org.mockito.BDDMockito.willThrow(new TokenCipherException("boom"))
                .given(tokenCipher).decrypt(ENCRYPTED);
        assertThat(provider.provide(7L, account(ENCRYPTED)).failure())
                .isEqualTo(MailboxAccessTokenProvider.Failure.TOKEN_UNAVAILABLE);

        org.mockito.BDDMockito.willReturn(" ")
                .given(tokenCipher).decrypt(ENCRYPTED);
        assertThat(provider.provide(7L, account(ENCRYPTED)).failure())
                .isEqualTo(MailboxAccessTokenProvider.Failure.TOKEN_UNAVAILABLE);
        verify(googleOAuthPort, org.mockito.Mockito.never()).refreshAccessToken(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void returnsAuthRejectedWhenGoogleRejectsRefresh() {
        given(tokenCipher.decrypt(ENCRYPTED)).willReturn(REFRESH);
        given(googleOAuthPort.refreshAccessToken(REFRESH))
                .willThrow(new GoogleAuthRejectedException("invalid_grant"));

        MailboxAccessTokenProvider.Result result = provider.provide(7L, account(ENCRYPTED));

        assertThat(result.failure()).isEqualTo(MailboxAccessTokenProvider.Failure.AUTH_REJECTED);
        assertThat(result.accessToken()).isNull();
    }

    @Test
    void returnsRefreshFailedOnOtherErrorsOrMissingAccessToken() {
        given(tokenCipher.decrypt(ENCRYPTED)).willReturn(REFRESH);
        org.mockito.BDDMockito.willThrow(new GoogleOAuthException("network"))
                .given(googleOAuthPort).refreshAccessToken(REFRESH);

        assertThat(provider.provide(7L, account(ENCRYPTED)).failure())
                .isEqualTo(MailboxAccessTokenProvider.Failure.REFRESH_FAILED);

        org.mockito.BDDMockito.willReturn(null)
                .given(googleOAuthPort).refreshAccessToken(REFRESH);
        assertThat(provider.provide(7L, account(ENCRYPTED)).failure())
                .isEqualTo(MailboxAccessTokenProvider.Failure.REFRESH_FAILED);

        org.mockito.BDDMockito.willReturn(new OAuthTokens(" ", null, "scope"))
                .given(googleOAuthPort).refreshAccessToken(REFRESH);
        assertThat(provider.provide(7L, account(ENCRYPTED)).failure())
                .isEqualTo(MailboxAccessTokenProvider.Failure.REFRESH_FAILED);
    }

    @Test
    void validatesConstructorAndResult() {
        assertThatThrownBy(() -> new MailboxAccessTokenProvider(null, googleOAuthPort))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailboxAccessTokenProvider(tokenCipher, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailboxAccessTokenProvider.Result(null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailboxAccessTokenProvider.Result(
                "token", MailboxAccessTokenProvider.Failure.TOKEN_UNAVAILABLE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailboxAccessTokenProvider.Result.failure(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MailboxAccessTokenProvider.Result.success(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static MailAccount account(String encryptedToken) {
        return new MailAccount(
                7L, "Mail", "user@example.com", null, 3L, MailAccountStatus.CONNECTED,
                encryptedToken, NOW.minusSeconds(10), null, null, NOW.minusSeconds(20), 1);
    }
}
