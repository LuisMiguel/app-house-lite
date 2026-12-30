package com.apphouse.mailbox.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class MailAccountTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-25T11:00:00Z");

    @Test
    void createsValidAccountNormalizingFields() {
        MailAccount account = new MailAccount(
                1L,
                "Group mail",
                "  User@Example.com  ",
                "  Team mailbox  ",
                10L,
                MailAccountStatus.PENDING_AUTH,
                " ",
                null,
                null,
                "   ",
                CREATED_AT,
                0);

        assertThat(account.id()).isEqualTo(1L);
        assertThat(account.name()).isEqualTo("Group mail");
        assertThat(account.email()).isEqualTo("user@example.com");
        assertThat(account.description()).isEqualTo("Team mailbox");
        assertThat(account.groupId()).isEqualTo(10L);
        assertThat(account.status()).isEqualTo(MailAccountStatus.PENDING_AUTH);
        assertThat(account.refreshTokenEncrypted()).isNull();
        assertThat(account.lastErrorMessage()).isNull();
        assertThat(account.createdAt()).isEqualTo(CREATED_AT);
        assertThat(account.version()).isZero();
        assertThat(account.hasRefreshToken()).isFalse();
    }

    @Test
    void blankDescriptionIsNormalizedToNull() {
        assertThat(accountWithEmail("user@example.com", "   ").description()).isNull();
        assertThat(accountWithEmail("user@example.com", null).description()).isNull();
    }

    @Test
    void rejectsMissingOrInvalidEmail() {
        assertThatThrownBy(() -> accountWithEmail(null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email");
        assertThatThrownBy(() -> accountWithEmail("   ", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email");
        assertThatThrownBy(() -> accountWithEmail("no-at-sign", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email");
        assertThatThrownBy(() -> accountWithEmail("user@localhost", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email");
        assertThatThrownBy(() -> accountWithEmail("a@@example.com", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email");
    }

    @Test
    void validatesEmailFormatLinearly() {
        assertThat(MailAccount.isValidEmail("user@example.com")).isTrue();
        assertThat(MailAccount.isValidEmail("user.name+tag@sub.example.co")).isTrue();
        assertThat(MailAccount.isValidEmail(null)).isFalse();
        assertThat(MailAccount.isValidEmail(" ")).isFalse();
        assertThat(MailAccount.isValidEmail("@example.com")).isFalse();
        assertThat(MailAccount.isValidEmail("user@")).isFalse();
        assertThat(MailAccount.isValidEmail("user@@example.com")).isFalse();
        assertThat(MailAccount.isValidEmail("user @example.com")).isFalse();
        assertThat(MailAccount.isValidEmail("user@example")).isFalse();
        assertThat(MailAccount.isValidEmail("user@.com")).isFalse();
        assertThat(MailAccount.isValidEmail("user@.example.com")).isTrue();
        assertThat(MailAccount.isValidEmail("user@example.com.")).isTrue();
        assertThat(MailAccount.isValidEmail("user@example..com")).isTrue();
    }

    @Test
    void rejectsInvalidCreationArguments() {
        assertThatThrownBy(() -> new MailAccount(
                null, null, "user@example.com", null, 1L, MailAccountStatus.PENDING_AUTH, null,
                null, null, null, CREATED_AT, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
        assertThatThrownBy(() -> new MailAccount(
                null, "   ", "user@example.com", null, 1L, MailAccountStatus.PENDING_AUTH, null,
                null, null, null, CREATED_AT, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
        assertThatThrownBy(() -> new MailAccount(
                null, "x".repeat(121), "user@example.com", null, 1L,
                MailAccountStatus.PENDING_AUTH, null, null, null, null, CREATED_AT, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("120");
        assertThatThrownBy(() -> new MailAccount(
                null, "Name", "user@example.com", null, null, MailAccountStatus.PENDING_AUTH,
                null, null, null, null, CREATED_AT, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("groupId");
        assertThatThrownBy(() -> new MailAccount(
                null, "Name", "user@example.com", null, 1L, null, null, null, null, null,
                CREATED_AT, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("status");
        assertThatThrownBy(() -> new MailAccount(
                null, "Name", "user@example.com", null, 1L, MailAccountStatus.PENDING_AUTH, null,
                null, null, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("creation date");
        assertThatThrownBy(() -> new MailAccount(
                null, "Name", "user@example.com", null, 1L, MailAccountStatus.PENDING_AUTH, null,
                null, null, null, CREATED_AT, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("version");
        assertThatThrownBy(() -> new MailAccount(
                null, "Name", "a".repeat(310) + "@example.com", null, 1L,
                MailAccountStatus.PENDING_AUTH, null, null, null, null, CREATED_AT, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email");
        assertThatThrownBy(() -> new MailAccount(
                null, "Name", "user@example.com", "x".repeat(501), 1L,
                MailAccountStatus.PENDING_AUTH, null, null, null, null, CREATED_AT, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("description");
        assertThatThrownBy(() -> new MailAccount(
                null, "Name", "user@example.com", null, 1L, MailAccountStatus.PENDING_AUTH, null,
                null, null, "x".repeat(501), CREATED_AT, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lastErrorMessage");
    }

    @Test
    void acceptsMaximumLengthDescription() {
        String description = "x".repeat(MailAccount.MAX_DESCRIPTION_LENGTH);

        MailAccount account = accountWithEmail("user@example.com", description);

        assertThat(account.description()).hasSize(MailAccount.MAX_DESCRIPTION_LENGTH);
    }

    @Test
    void withDetailsRenamesUpdatesDescriptionAndKeepsStateWhenStatusIsNull() {
        MailAccount account = connectedAccount();

        MailAccount updated = account.withDetails("New name", "New description", null, 4);

        assertThat(updated.id()).isEqualTo(account.id());
        assertThat(updated.name()).isEqualTo("New name");
        assertThat(updated.email()).isEqualTo("user@gmail.com");
        assertThat(updated.description()).isEqualTo("New description");
        assertThat(updated.status()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(updated.refreshTokenEncrypted()).isEqualTo("encrypted-token");
        assertThat(updated.connectedAt()).isEqualTo(account.connectedAt());
        assertThat(updated.version()).isEqualTo(4);
    }

    @Test
    void withDetailsClearsDescriptionWhenNullOrBlank() {
        MailAccount account = connectedAccount();

        assertThat(account.withDetails("Mail", null, null, 4).description()).isNull();
        assertThat(account.withDetails("Mail", "   ", null, 4).description()).isNull();
    }

    @Test
    void withDetailsAllowsDisablingFromAnyNonDisabledState() {
        for (MailAccountStatus status : MailAccountStatus.values()) {
            if (status == MailAccountStatus.DISABLED) {
                continue;
            }
            MailAccount account = new MailAccount(
                    1L, "Mail", "user@gmail.com", "Desc", 10L, status, "encrypted", NOW, null,
                    null, CREATED_AT, 2);

            MailAccount disabled = account.withDetails("Mail", "Desc", MailAccountStatus.DISABLED, 2);

            assertThat(disabled.status()).isEqualTo(MailAccountStatus.DISABLED);
            assertThat(disabled.version()).isEqualTo(2);
            assertThat(disabled.email()).isEqualTo("user@gmail.com");
            assertThat(disabled.description()).isEqualTo("Desc");
        }
    }

    @Test
    void withDetailsAllowsReEnablingDisabledAccountOnlyWithConsistentToken() {
        MailAccount disabledWithToken = new MailAccount(
                1L, "Mail", "user@gmail.com", null, 10L, MailAccountStatus.DISABLED, "encrypted",
                NOW, null, null, CREATED_AT, 3);
        MailAccount disabledWithoutToken = new MailAccount(
                1L, "Mail", "user@gmail.com", null, 10L, MailAccountStatus.DISABLED, null,
                null, null, null, CREATED_AT, 3);

        assertThat(disabledWithToken.withDetails(
                "Mail", null, MailAccountStatus.CONNECTED, 3).status())
                .isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(disabledWithToken.withDetails(
                "Mail", null, MailAccountStatus.DISABLED, 3).status())
                .isEqualTo(MailAccountStatus.DISABLED);
        assertThat(disabledWithoutToken.withDetails(
                "Mail", null, MailAccountStatus.PENDING_AUTH, 3).status())
                .isEqualTo(MailAccountStatus.PENDING_AUTH);

        assertThatThrownBy(() -> disabledWithoutToken.withDetails(
                "Mail", null, MailAccountStatus.CONNECTED, 3))
                .isInstanceOf(MailAccountInvalidStateException.class);
        assertThatThrownBy(() -> disabledWithToken.withDetails(
                "Mail", null, MailAccountStatus.PENDING_AUTH, 3))
                .isInstanceOf(MailAccountInvalidStateException.class);
        assertThatThrownBy(() -> disabledWithToken.withDetails(
                "Mail", null, MailAccountStatus.ERROR, 3))
                .isInstanceOf(MailAccountInvalidStateException.class);
    }

    @Test
    void withDetailsRejectsOtherManualStateChanges() {
        MailAccount pending = new MailAccount(
                1L, "Mail", "user@gmail.com", null, 10L, MailAccountStatus.PENDING_AUTH, null,
                null, null, null, CREATED_AT, 0);
        MailAccount connected = connectedAccount();
        MailAccount error = new MailAccount(
                1L, "Mail", "user@gmail.com", null, 10L, MailAccountStatus.ERROR, "encrypted",
                NOW, NOW, "MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR", CREATED_AT, 1);

        assertThatThrownBy(() -> pending.withDetails(
                "Mail", null, MailAccountStatus.CONNECTED, 0))
                .isInstanceOf(MailAccountInvalidStateException.class);
        assertThatThrownBy(() -> connected.withDetails(
                "Mail", null, MailAccountStatus.PENDING_AUTH, 0))
                .isInstanceOf(MailAccountInvalidStateException.class);
        assertThatThrownBy(() -> connected.withDetails(
                "Mail", null, MailAccountStatus.ERROR, 0))
                .isInstanceOf(MailAccountInvalidStateException.class);
        assertThatThrownBy(() -> error.withDetails(
                "Mail", null, MailAccountStatus.CONNECTED, 1))
                .isInstanceOf(MailAccountInvalidStateException.class);
    }

    @Test
    void markConnectedSetsConnectedStateAndClearsErrorsKeepingRegisteredEmail() {
        MailAccount account = new MailAccount(
                1L, "Mail", "user@gmail.com", "Desc", 10L, MailAccountStatus.PENDING_AUTH, null,
                null, NOW, "MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR", CREATED_AT, 0);

        MailAccount connected = account.markConnected(
                "  User@Gmail.com ", "encrypted-new", NOW.plusSeconds(5));

        assertThat(connected.status()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(connected.email()).isEqualTo("user@gmail.com");
        assertThat(connected.description()).isEqualTo("Desc");
        assertThat(connected.refreshTokenEncrypted()).isEqualTo("encrypted-new");
        assertThat(connected.connectedAt()).isEqualTo(NOW.plusSeconds(5));
        assertThat(connected.lastErrorAt()).isNull();
        assertThat(connected.lastErrorMessage()).isNull();
        assertThat(connected.version()).isEqualTo(0);
        assertThat(connected.hasRefreshToken()).isTrue();
    }

    @Test
    void markConnectedReplacesTokenOnReconnectWithSameEmailIgnoringCase() {
        MailAccount account = connectedAccount();

        MailAccount reconnected = account.markConnected(
                "USER@GMAIL.COM", "encrypted-second", NOW.plusSeconds(60));

        assertThat(reconnected.status()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(reconnected.email()).isEqualTo("user@gmail.com");
        assertThat(reconnected.description()).isEqualTo(account.description());
        assertThat(reconnected.refreshTokenEncrypted()).isEqualTo("encrypted-second");
        assertThat(reconnected.connectedAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(reconnected.version()).isEqualTo(account.version());
    }

    @Test
    void markConnectedRejectsMismatchDisabledInvalidArguments() {
        MailAccount connected = connectedAccount();
        MailAccount disabled = new MailAccount(
                1L, "Mail", "user@gmail.com", null, 10L, MailAccountStatus.DISABLED, null, null,
                null, null, CREATED_AT, 0);

        assertThatThrownBy(() -> connected.markConnected("other@gmail.com", "enc", NOW))
                .isInstanceOf(MailAccountEmailMismatchException.class);
        assertThatThrownBy(() -> disabled.markConnected("user@gmail.com", "enc", NOW))
                .isInstanceOf(MailAccountInvalidStateException.class);
        assertThatThrownBy(() -> connected.markConnected(" ", "enc", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email");
        assertThatThrownBy(() -> connected.markConnected("user@gmail.com", " ", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("token");
        assertThatThrownBy(() -> connected.markConnected("user@gmail.com", "enc", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Connection date");
    }

    @Test
    void markErrorKeepsEmailDescriptionTokenAndConnectionDate() {
        MailAccount account = connectedAccount();

        MailAccount error = account.markError(
                MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED, NOW.plusSeconds(30));

        assertThat(error.status()).isEqualTo(MailAccountStatus.ERROR);
        assertThat(error.email()).isEqualTo("user@gmail.com");
        assertThat(error.description()).isEqualTo(account.description());
        assertThat(error.refreshTokenEncrypted()).isEqualTo("encrypted-token");
        assertThat(error.connectedAt()).isEqualTo(account.connectedAt());
        assertThat(error.lastErrorAt()).isEqualTo(NOW.plusSeconds(30));
        assertThat(error.lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED);
        assertThat(error.version()).isEqualTo(account.version());
    }

    @Test
    void markErrorRejectsDisabledAccountAndInvalidArguments() {
        MailAccount disabled = new MailAccount(
                1L, "Mail", "user@gmail.com", null, 10L, MailAccountStatus.DISABLED, null, null,
                null, null, CREATED_AT, 0);
        MailAccount account = connectedAccount();

        assertThatThrownBy(() -> disabled.markError("reason", NOW))
                .isInstanceOf(MailAccountInvalidStateException.class);
        assertThatThrownBy(() -> account.markError(" ", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("reason");
        assertThatThrownBy(() -> account.markError(null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("reason");
        assertThatThrownBy(() -> account.markError("reason", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("date");
    }

    @Test
    void recordErrorOnlyUpdatesErrorFields() {
        MailAccount account = connectedAccount();

        MailAccount recorded = account.recordError(
                MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_DUPLICATED, NOW.plusSeconds(5));

        assertThat(recorded.status()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(recorded.email()).isEqualTo(account.email());
        assertThat(recorded.description()).isEqualTo(account.description());
        assertThat(recorded.refreshTokenEncrypted()).isEqualTo(account.refreshTokenEncrypted());
        assertThat(recorded.connectedAt()).isEqualTo(account.connectedAt());
        assertThat(recorded.lastErrorAt()).isEqualTo(NOW.plusSeconds(5));
        assertThat(recorded.lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_DUPLICATED);
        assertThat(recorded.version()).isEqualTo(account.version());
    }

    @Test
    void recordErrorValidatesReasonAndDate() {
        MailAccount account = connectedAccount();

        assertThatThrownBy(() -> account.recordError(" ", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("reason");
        assertThatThrownBy(() -> account.recordError("reason", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("date");
    }

    @Test
    void statusEnumExposesExpectedValues() {
        assertThat(MailAccountStatus.values()).containsExactly(
                MailAccountStatus.PENDING_AUTH,
                MailAccountStatus.CONNECTED,
                MailAccountStatus.ERROR,
                MailAccountStatus.DISABLED);
    }

    private static MailAccount connectedAccount() {
        return new MailAccount(
                1L, "Mail", "user@gmail.com", "Desc", 10L, MailAccountStatus.CONNECTED,
                "encrypted-token", NOW, null, null, CREATED_AT, 2);
    }

    private static MailAccount accountWithEmail(String email, String description) {
        return new MailAccount(
                null, "Mail", email, description, 10L, MailAccountStatus.PENDING_AUTH, null,
                null, null, null, CREATED_AT, 0);
    }
}
