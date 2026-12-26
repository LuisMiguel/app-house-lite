package com.apphouse.mailbox.application.service;

import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Obtiene un access token de Gmail a partir de una cuenta descifrando su refresh token y
 * refrescándolo con Google. Java puro y reutilizable por sincronización y descarga de adjuntos;
 * expone fallos tipados y nunca registra tokens ni el email.
 */
public final class MailboxAccessTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(MailboxAccessTokenProvider.class);

    public enum Failure {
        TOKEN_UNAVAILABLE,
        AUTH_REJECTED,
        REFRESH_FAILED
    }

    public record Result(String accessToken, Failure failure) {

        public Result {
            if (accessToken == null && failure == null) {
                throw new IllegalArgumentException("Token result requires a token or a failure");
            }
            if (accessToken != null && failure != null) {
                throw new IllegalArgumentException("Token result cannot have both token and failure");
            }
        }

        public static Result success(String accessToken) {
            if (accessToken == null || accessToken.isBlank()) {
                throw new IllegalArgumentException("Access token must not be blank");
            }
            return new Result(accessToken, null);
        }

        public static Result failure(Failure failure) {
            if (failure == null) {
                throw new IllegalArgumentException("Token failure is required");
            }
            return new Result(null, failure);
        }

        public boolean isSuccess() {
            return accessToken != null;
        }
    }

    private final TokenCipher tokenCipher;
    private final GoogleOAuthPort googleOAuthPort;

    public MailboxAccessTokenProvider(TokenCipher tokenCipher, GoogleOAuthPort googleOAuthPort) {
        if (tokenCipher == null) {
            throw new IllegalArgumentException("TokenCipher is required");
        }
        if (googleOAuthPort == null) {
            throw new IllegalArgumentException("GoogleOAuthPort is required");
        }
        this.tokenCipher = tokenCipher;
        this.googleOAuthPort = googleOAuthPort;
    }

    public Result provide(Long accountId, MailAccount account) {
        String refreshToken = decryptRefreshToken(accountId, account);
        if (refreshToken == null) {
            return Result.failure(Failure.TOKEN_UNAVAILABLE);
        }
        OAuthTokens tokens;
        try {
            tokens = googleOAuthPort.refreshAccessToken(refreshToken);
        } catch (GoogleAuthRejectedException ex) {
            log.warn(
                    "Mailbox token refresh rejected accountId={} cause={}",
                    accountId,
                    ex.getClass().getSimpleName());
            return Result.failure(Failure.AUTH_REJECTED);
        } catch (RuntimeException ex) {
            log.warn(
                    "Mailbox token refresh failed accountId={} cause={}",
                    accountId,
                    ex.getClass().getSimpleName());
            return Result.failure(Failure.REFRESH_FAILED);
        }
        if (tokens == null || tokens.accessToken() == null || tokens.accessToken().isBlank()) {
            log.warn("Mailbox token refresh returned no access token accountId={}", accountId);
            return Result.failure(Failure.REFRESH_FAILED);
        }
        return Result.success(tokens.accessToken());
    }

    private String decryptRefreshToken(Long accountId, MailAccount account) {
        if (account == null || !account.hasRefreshToken()) {
            return null;
        }
        try {
            String refreshToken = tokenCipher.decrypt(account.refreshTokenEncrypted());
            return refreshToken == null || refreshToken.isBlank() ? null : refreshToken;
        } catch (RuntimeException ex) {
            log.warn(
                    "Mailbox token decryption failed accountId={} cause={}",
                    accountId,
                    ex.getClass().getSimpleName());
            return null;
        }
    }
}
