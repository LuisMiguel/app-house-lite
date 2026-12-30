package com.apphouse.mailbox.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MailboxDomainModelTest {

    @Test
    void accountQueryValidatesPageAndSize() {
        MailAccountQuery query = new MailAccountQuery(0, 100);

        assertThat(query.page()).isZero();
        assertThat(query.size()).isEqualTo(100);
        assertThatThrownBy(() -> new MailAccountQuery(-1, 20))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("page");
        assertThatThrownBy(() -> new MailAccountQuery(0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("size");
        assertThatThrownBy(() -> new MailAccountQuery(0, 101))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("size");
    }

    @Test
    void accountPageNormalizesNullContentAndCopiesList() {
        List<MailAccount> source = new ArrayList<>();
        MailAccountPage page = new MailAccountPage(source, 0, 20, 0, 0);
        MailAccountPage empty = new MailAccountPage(null, 0, 20, 0, 0);

        assertThat(empty.content()).isEmpty();
        assertThat(page.content()).isEmpty();
        source.add(new MailAccount(
                1L, "Mail", "user@example.com", null, 1L, MailAccountStatus.PENDING_AUTH, null,
                null, null, null, Instant.parse("2026-12-25T10:00:00Z"), 0));
        assertThat(page.content()).isEmpty();
    }

    @Test
    void messageQueryRequiresPositiveMaxResults() {
        MailMessageQuery query = new MailMessageQuery("from:user", 10, "token");

        assertThat(query.search()).isEqualTo("from:user");
        assertThat(query.maxResults()).isEqualTo(10);
        assertThat(query.pageToken()).isEqualTo("token");
        assertThatThrownBy(() -> new MailMessageQuery("q", 0, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxResults");
        assertThatThrownBy(() -> new MailMessageQuery("q", -1, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxResults");
    }

    @Test
    void messageModelsNormalizeCollectionsAndKeepValues() {
        Instant receivedAt = Instant.parse("2026-12-25T09:00:00Z");
        MailMessagePart child = new MailMessagePart(
                "1.2", "application/pdf", "file.pdf", 10L, "att-1", null);
        MailMessagePart part = new MailMessagePart(
                "1", "multipart/mixed", null, 0L, null, List.of(child));
        MailMessageSummary summary = new MailMessageSummary(
                "m1", "t1", "Subject", "sender@example.com", null, receivedAt, "snippet",
                true, List.of(part));
        MailMessageSummary summaryWithNullParts = new MailMessageSummary(
                "m2", "t2", null, null, List.of("a@example.com"), receivedAt, null, false, null);
        MailMessage message = new MailMessage(
                "m1", "t1", "Subject", "sender@example.com", List.of("b@example.com"),
                receivedAt, "snippet", true, "body", List.of(part));
        MailMessage messageWithNulls = new MailMessage(
                "m2", "t2", null, null, null, receivedAt, null, false, null, null);
        MailboxMessagePage page = new MailboxMessagePage(List.of(summary), "next");
        MailboxMessagePage emptyPage = new MailboxMessagePage(null, null);
        MailAttachment attachment = new MailAttachment("f.pdf", "application/pdf", new byte[] {1});

        assertThat(child.children()).isEmpty();
        assertThat(part.children()).containsExactly(child);
        assertThat(summary.recipients()).isEmpty();
        assertThat(summary.parts()).containsExactly(part);
        assertThat(summaryWithNullParts.parts()).isEmpty();
        assertThat(message.messageId()).isEqualTo("m1");
        assertThat(message.body()).isEqualTo("body");
        assertThat(messageWithNulls.recipients()).isEmpty();
        assertThat(messageWithNulls.parts()).isEmpty();
        assertThat(page.messages()).containsExactly(summary);
        assertThat(page.nextPageToken()).isEqualTo("next");
        assertThat(emptyPage.messages()).isEmpty();
        assertThat(attachment.filename()).isEqualTo("f.pdf");
        assertThat(attachment.content()).containsExactly(1);
    }

    @Test
    void oauthModelsRedactTokensInToString() {
        OAuthTokens tokens = new OAuthTokens("access-secret", "refresh-secret", "scope");

        assertThat(tokens.accessToken()).isEqualTo("access-secret");
        assertThat(tokens.refreshToken()).isEqualTo("refresh-secret");
        assertThat(tokens.scope()).isEqualTo("scope");
        assertThat(tokens.toString())
                .isEqualTo("OAuthTokens[redacted]")
                .doesNotContain("access-secret")
                .doesNotContain("refresh-secret");
        assertThat(new OAuthState(5L, 7L).accountId()).isEqualTo(5L);
        assertThat(new OAuthState(5L, 7L).actorId()).isEqualTo(7L);
        assertThat(new OAuthResult[] {
                OAuthResult.CONNECTED, OAuthResult.DENIED, OAuthResult.ERROR}).hasSize(3);
        assertThat(new OAuthCallbackResult(OAuthResult.ERROR, null, "http://front").result())
                .isEqualTo(OAuthResult.ERROR);
        assertThat(new AuthorizeResult("https://accounts.google.com").authorizationUrl())
                .isEqualTo("https://accounts.google.com");
    }

    @Test
    void domainExceptionsExposeMessageAndCause() {
        Throwable cause = new IllegalStateException("root");

        assertThat(new MailAccountNotFoundException("missing").getMessage()).isEqualTo("missing");
        assertThat(new MailAccountEmailDuplicatedException("duplicated").getMessage())
                .isEqualTo("duplicated");
        assertThat(new MailAccountEmailMismatchException("mismatch").getMessage())
                .isEqualTo("mismatch");
        assertThat(new MailAccountHasDataException("has data").getMessage())
                .isEqualTo("has data");
        assertThat(new MailAccountInvalidStateException("invalid").getMessage())
                .isEqualTo("invalid");
        assertThat(new GoogleOAuthException("oauth", cause).getCause()).isSameAs(cause);
        assertThat(new GoogleAuthRejectedException("rejected", cause).getCause()).isSameAs(cause);
        assertThat(new MailboxGatewayException("gateway", cause).getCause()).isSameAs(cause);
        assertThat(new TokenCipherException("cipher", cause).getCause()).isSameAs(cause);
        assertThat(MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_DUPLICATED)
                .isEqualTo("MAIL_ACCOUNT_EMAIL_DUPLICATED");
        assertThat(MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_MISMATCH)
                .isEqualTo("MAIL_ACCOUNT_EMAIL_MISMATCH");
        assertThat(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED)
                .isEqualTo("MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED");
        assertThat(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR)
                .isEqualTo("MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR");
        assertThat(MailAccountErrorReasons.USER_DENIED).isEqualTo("USER_DENIED");
    }
}
