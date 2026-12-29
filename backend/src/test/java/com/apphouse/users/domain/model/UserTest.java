package com.apphouse.users.domain.model;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-19T10:00:00Z");

    @Test
    void normalizesEmailToTrimmedLowercase() {
        User user = new User(
                null,
                "  Jane.Doe@Example.COM ",
                "Jane",
                "Doe",
                UserStatus.PENDING,
                null,
                CREATED_AT,
                null,
                null);

        assertThat(user.email()).isEqualTo("jane.doe@example.com");
        assertThat(user.status()).isEqualTo(UserStatus.PENDING);
        assertThat(user.groupId()).isNull();
        assertThat(user.approvedAt()).isNull();
        assertThat(user.lastAccessAt()).isNull();
    }

    @Test
    void normalizeEmailAcceptsBoundaryValidEmail() {
        assertThat(User.normalizeEmail("a@b.co")).isEqualTo("a@b.co");
    }

    @Test
    void normalizeEmailRejectsNullBlankAndInvalidFormats() {
        assertThatThrownBy(() -> User.normalizeEmail(null))
                .isInstanceOf(InvalidEmailException.class)
                .hasMessageContaining("required");
        assertThatThrownBy(() -> User.normalizeEmail("   "))
                .isInstanceOf(InvalidEmailException.class)
                .hasMessageContaining("required");
        assertThatThrownBy(() -> User.normalizeEmail("no-at-sign"))
                .isInstanceOf(InvalidEmailException.class)
                .hasMessageContaining("format");
        assertThatThrownBy(() -> User.normalizeEmail("user@domain"))
                .isInstanceOf(InvalidEmailException.class)
                .hasMessageContaining("format");
        assertThatThrownBy(() -> User.normalizeEmail("user name@domain.com"))
                .isInstanceOf(InvalidEmailException.class)
                .hasMessageContaining("format");
    }

    @Test
    void normalizeEmailAcceptsSameValidSetAsRegex() {
        assertThat(User.normalizeEmail("a@b..c")).isEqualTo("a@b..c");
        assertThat(User.normalizeEmail("a@.b.c")).isEqualTo("a@.b.c");
        assertThat(User.normalizeEmail("a.b@c.co")).isEqualTo("a.b@c.co");
        assertThat(User.normalizeEmail("a@b.c.")).isEqualTo("a@b.c.");
        assertThat(User.normalizeEmail("  A@B.CO  ")).isEqualTo("a@b.co");
    }

    @Test
    void normalizeEmailRejectsMultipleAtAndInvalidAtPositions() {
        for (String invalid : new String[] {
                "a@@b.co", "a@b@c.co", "@b.co", "a@", "@", "a@b.co@c.co"}) {
            assertThatThrownBy(() -> User.normalizeEmail(invalid))
                    .isInstanceOf(InvalidEmailException.class)
                    .hasMessage("Email format is not valid");
        }
    }

    @Test
    void normalizeEmailRejectsEveryAsciiRegexWhitespaceAtAnyPosition() {
        for (char whitespace : new char[] {' ', '\t', '\n', '\u000B', '\f', '\r'}) {
            String local = "a" + whitespace + "b@c.co";
            String domain = "a@b" + whitespace + "c.co";
            String dotSide = "a@b" + whitespace + ".co";
            assertThatThrownBy(() -> User.normalizeEmail(local))
                    .isInstanceOf(InvalidEmailException.class)
                    .hasMessage("Email format is not valid");
            assertThatThrownBy(() -> User.normalizeEmail(domain))
                    .isInstanceOf(InvalidEmailException.class)
                    .hasMessage("Email format is not valid");
            assertThatThrownBy(() -> User.normalizeEmail(dotSide))
                    .isInstanceOf(InvalidEmailException.class)
                    .hasMessage("Email format is not valid");
        }
    }

    @Test
    void normalizeEmailRejectsDomainWithoutSurroundedDot() {
        for (String invalid : new String[] {
                "user@domain", "user@domain.", "user@.domain", "a@.", "a@..", "a@.b"}) {
            assertThatThrownBy(() -> User.normalizeEmail(invalid))
                    .isInstanceOf(InvalidEmailException.class)
                    .hasMessage("Email format is not valid");
        }
    }

    @Test
    void normalizeEmailHandlesLongInputLinearly() {
        String longLocal = "a".repeat(10_000);
        String longDomain = "b".repeat(9_995) + ".co";
        String valid = longLocal + "@" + longDomain;
        assertThat(User.normalizeEmail(valid)).isEqualTo(valid);

        String withoutAt = "a".repeat(20_000);
        assertThatThrownBy(() -> User.normalizeEmail(withoutAt))
                .isInstanceOf(InvalidEmailException.class)
                .hasMessage("Email format is not valid");

        String withoutInteriorDot = "a".repeat(10_000) + "@" + "b".repeat(10_000);
        assertThatThrownBy(() -> User.normalizeEmail(withoutInteriorDot))
                .isInstanceOf(InvalidEmailException.class)
                .hasMessage("Email format is not valid");
    }

    @Test
    void namesMustNotBeBlank() {
        assertThatThrownBy(() -> new User(
                null, "a@b.co", " ", "Doe", UserStatus.PENDING, null, CREATED_AT, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("first name");
        assertThatThrownBy(() -> new User(
                null, "a@b.co", null, "Doe", UserStatus.PENDING, null, CREATED_AT, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("first name");
        assertThatThrownBy(() -> new User(
                null, "a@b.co", "Jane", " ", UserStatus.PENDING, null, CREATED_AT, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("last name");
        assertThatThrownBy(() -> new User(
                null, "a@b.co", "Jane", null, UserStatus.PENDING, null, CREATED_AT, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("last name");
    }

    @Test
    void allowsBothNamesEmptyToRepresentLegacyOrInitialAdminUsers() {
        User bothEmpty = new User(
                null, "a@b.co", "", "", UserStatus.APPROVED, null, CREATED_AT, null, null);
        User bothNull = new User(
                null, "a@b.co", null, null, UserStatus.APPROVED, null, CREATED_AT, null, null);
        User bothBlank = new User(
                null, "a@b.co", "  ", " ", UserStatus.APPROVED, null, CREATED_AT, null, null);

        assertThat(bothEmpty.firstName()).isEmpty();
        assertThat(bothEmpty.lastName()).isEmpty();
        assertThat(bothNull.firstName()).isEmpty();
        assertThat(bothNull.lastName()).isEmpty();
        assertThat(bothBlank.firstName()).isEmpty();
        assertThat(bothBlank.lastName()).isEmpty();
    }

    @Test
    void withNamesIfMissingCompletesBothNamesTrimmedPreservingOtherFields() {
        User original = new User(
                1L, "a@b.co", "", "", UserStatus.APPROVED, 5L, CREATED_AT, CREATED_AT,
                CREATED_AT, 4);

        User completed = original.withNamesIfMissing(" Ada ", " Lovelace ");

        assertThat(completed.firstName()).isEqualTo("Ada");
        assertThat(completed.lastName()).isEqualTo("Lovelace");
        assertThat(completed.id()).isEqualTo(original.id());
        assertThat(completed.email()).isEqualTo(original.email());
        assertThat(completed.status()).isEqualTo(original.status());
        assertThat(completed.groupId()).isEqualTo(original.groupId());
        assertThat(completed.createdAt()).isEqualTo(original.createdAt());
        assertThat(completed.approvedAt()).isEqualTo(original.approvedAt());
        assertThat(completed.lastAccessAt()).isEqualTo(original.lastAccessAt());
        assertThat(completed.version()).isEqualTo(original.version());
    }

    @Test
    void withNamesIfMissingDoesNotOverwriteExistingNames() {
        User original = new User(
                1L, "a@b.co", "Jane", "Doe", UserStatus.APPROVED, 5L, CREATED_AT, CREATED_AT,
                null, 4);

        User same = original.withNamesIfMissing("Other", "Name");

        assertThat(same.firstName()).isEqualTo("Jane");
        assertThat(same.lastName()).isEqualTo("Doe");
        assertThat(same).isSameAs(original);
    }

    @Test
    void withNamesIfMissingRejectsIncompleteReceivedNamesAndComposesWithLastAccess() {
        User original = new User(
                1L, "a@b.co", "", "", UserStatus.APPROVED, 5L, CREATED_AT, CREATED_AT,
                null, 4);

        assertThatThrownBy(() -> original.withNamesIfMissing(" ", "Lovelace"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> original.withNamesIfMissing("Ada", null))
                .isInstanceOf(IllegalArgumentException.class);

        Instant lastAccess = Instant.parse("2026-12-25T09:00:00Z");
        User completed = original
                .withNamesIfMissing("Ada", "Lovelace")
                .withLastAccess(lastAccess);
        assertThat(completed.firstName()).isEqualTo("Ada");
        assertThat(completed.lastName()).isEqualTo("Lovelace");
        assertThat(completed.lastAccessAt()).isEqualTo(lastAccess);
        assertThat(completed.version()).isEqualTo(4);
    }

    @Test
    void statusIsRequired() {
        assertThatThrownBy(() -> new User(
                null, "a@b.co", "Jane", "Doe", null, null, CREATED_AT, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("status");
    }

    @Test
    void enumsExposeExpectedValues() {
        assertThat(UserStatus.values())
                .containsExactly(
                        UserStatus.PENDING,
                        UserStatus.APPROVED,
                        UserStatus.REJECTED,
                        UserStatus.DISABLED);
        assertThat(ModuleRole.values())
                .containsExactly(ModuleRole.NO_ACCESS, ModuleRole.READER, ModuleRole.ADMIN);
    }

    @Test
    void versionDefaultsToZeroAndExplicitVersionIsKept() {
        User legacy = new User(
                null, "a@b.co", "Jane", "Doe", UserStatus.PENDING, null, CREATED_AT, null, null);
        User versioned = new User(
                null, "a@b.co", "Jane", "Doe", UserStatus.PENDING, null, CREATED_AT, null, null, 7);

        assertThat(legacy.version()).isZero();
        assertThat(versioned.version()).isEqualTo(7);
    }

    private static User user(UserStatus status, Long groupId, Instant approvedAt) {
        return new User(1L, "jane@example.com", "Jane", "Doe", status, groupId, CREATED_AT,
                approvedAt, null, 3);
    }

    @Test
    void withDetailsUpdatesNamesAndExpectedVersionPreservingOtherFields() {
        Instant approvedAt = Instant.parse("2026-12-20T10:00:00Z");
        User original = user(UserStatus.APPROVED, 9L, approvedAt);

        User updated = original.withDetails("Janet", "Smith", 7);

        assertThat(updated.firstName()).isEqualTo("Janet");
        assertThat(updated.lastName()).isEqualTo("Smith");
        assertThat(updated.version()).isEqualTo(7);
        assertThat(updated.id()).isEqualTo(original.id());
        assertThat(updated.email()).isEqualTo(original.email());
        assertThat(updated.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(updated.groupId()).isEqualTo(9L);
        assertThat(updated.createdAt()).isEqualTo(CREATED_AT);
        assertThat(updated.approvedAt()).isEqualTo(approvedAt);
    }

    @Test
    void withDetailsRejectsBlankNames() {
        User original = user(UserStatus.APPROVED, 9L, null);

        assertThatThrownBy(() -> original.withDetails(" ", "Smith", 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("first name");
        assertThatThrownBy(() -> original.withDetails("Janet", null, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("last name");
    }

    @Test
    void changeGroupIsAllowedForApprovedAndDisabledWithExpectedVersion() {
        User approved = user(UserStatus.APPROVED, 9L, CREATED_AT);
        User disabled = user(UserStatus.DISABLED, 9L, CREATED_AT);

        User changedApproved = approved.changeGroup(12L, 4);
        User changedDisabled = disabled.changeGroup(13L, 5);

        assertThat(changedApproved.groupId()).isEqualTo(12L);
        assertThat(changedApproved.version()).isEqualTo(4);
        assertThat(changedApproved.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(changedDisabled.groupId()).isEqualTo(13L);
        assertThat(changedDisabled.version()).isEqualTo(5);
        assertThat(changedDisabled.status()).isEqualTo(UserStatus.DISABLED);
    }

    @Test
    void changeGroupRejectsNullGroupAndInvalidStates() {
        User approved = user(UserStatus.APPROVED, 9L, CREATED_AT);

        assertThatThrownBy(() -> approved.changeGroup(null, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Group");
        assertThatThrownBy(() -> user(UserStatus.PENDING, null, null).changeGroup(2L, 1))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> user(UserStatus.REJECTED, null, null).changeGroup(2L, 1))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void approveSetsApprovedGroupAndDateAndKeepsVersion() {
        User pending = user(UserStatus.PENDING, null, null);
        Instant approvedAt = Instant.parse("2026-12-21T10:00:00Z");

        User approved = pending.approve(8L, approvedAt);

        assertThat(approved.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(approved.groupId()).isEqualTo(8L);
        assertThat(approved.approvedAt()).isEqualTo(approvedAt);
        assertThat(approved.version()).isEqualTo(3);
        assertThat(approved.firstName()).isEqualTo("Jane");
    }

    @Test
    void approveRejectsInvalidTransitionsAndMissingData() {
        User pending = user(UserStatus.PENDING, null, null);
        Instant now = Instant.parse("2026-12-21T10:00:00Z");

        assertThatThrownBy(() -> pending.approve(null, now))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Group");
        assertThatThrownBy(() -> pending.approve(8L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Approval");
        assertThatThrownBy(() -> user(UserStatus.APPROVED, 8L, now).approve(8L, now))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> user(UserStatus.REJECTED, null, null).approve(8L, now))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> user(UserStatus.DISABLED, 8L, now).approve(8L, now))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void rejectClearsGroupAndApprovalDateOnlyFromPending() {
        User rejected = user(UserStatus.PENDING, 8L, CREATED_AT).reject();

        assertThat(rejected.status()).isEqualTo(UserStatus.REJECTED);
        assertThat(rejected.groupId()).isNull();
        assertThat(rejected.approvedAt()).isNull();
        assertThat(rejected.version()).isEqualTo(3);
        for (UserStatus status : new UserStatus[] {
                UserStatus.APPROVED, UserStatus.REJECTED, UserStatus.DISABLED}) {
            assertThatThrownBy(() -> user(status, 8L, CREATED_AT).reject())
                    .isInstanceOf(InvalidStateTransitionException.class);
        }
    }

    @Test
    void reopenClearsGroupAndApprovalDateOnlyFromRejected() {
        User reopened = user(UserStatus.REJECTED, 8L, CREATED_AT).reopen();

        assertThat(reopened.status()).isEqualTo(UserStatus.PENDING);
        assertThat(reopened.groupId()).isNull();
        assertThat(reopened.approvedAt()).isNull();
        assertThat(reopened.version()).isEqualTo(3);
        for (UserStatus status : new UserStatus[] {
                UserStatus.PENDING, UserStatus.APPROVED, UserStatus.DISABLED}) {
            assertThatThrownBy(() -> user(status, 8L, CREATED_AT).reopen())
                    .isInstanceOf(InvalidStateTransitionException.class);
        }
    }

    @Test
    void disablePreservesGroupApprovalAndVersionOnlyFromApproved() {
        Instant approvedAt = Instant.parse("2026-12-20T10:00:00Z");
        User disabled = user(UserStatus.APPROVED, 8L, approvedAt).disable();

        assertThat(disabled.status()).isEqualTo(UserStatus.DISABLED);
        assertThat(disabled.groupId()).isEqualTo(8L);
        assertThat(disabled.approvedAt()).isEqualTo(approvedAt);
        assertThat(disabled.version()).isEqualTo(3);
        for (UserStatus status : new UserStatus[] {
                UserStatus.PENDING, UserStatus.REJECTED, UserStatus.DISABLED}) {
            assertThatThrownBy(() -> user(status, 8L, approvedAt).disable())
                    .isInstanceOf(InvalidStateTransitionException.class);
        }
    }

    @Test
    void enablePreservesGroupApprovalAndVersionOnlyFromDisabled() {
        Instant approvedAt = Instant.parse("2026-12-20T10:00:00Z");
        User enabled = user(UserStatus.DISABLED, 8L, approvedAt).enable();

        assertThat(enabled.status()).isEqualTo(UserStatus.APPROVED);
        assertThat(enabled.groupId()).isEqualTo(8L);
        assertThat(enabled.approvedAt()).isEqualTo(approvedAt);
        assertThat(enabled.version()).isEqualTo(3);
        for (UserStatus status : new UserStatus[] {
                UserStatus.PENDING, UserStatus.REJECTED, UserStatus.APPROVED}) {
            assertThatThrownBy(() -> user(status, 8L, approvedAt).enable())
                    .isInstanceOf(InvalidStateTransitionException.class);
        }
    }

    @Test
    void withLastAccessUpdatesDatePreservingAllOtherFieldsAndVersion() {
        Instant lastAccess = Instant.parse("2026-12-25T09:00:00Z");
        User original = user(UserStatus.APPROVED, 8L, CREATED_AT);

        User updated = original.withLastAccess(lastAccess);

        assertThat(updated.lastAccessAt()).isEqualTo(lastAccess);
        assertThat(updated.id()).isEqualTo(original.id());
        assertThat(updated.email()).isEqualTo(original.email());
        assertThat(updated.firstName()).isEqualTo(original.firstName());
        assertThat(updated.lastName()).isEqualTo(original.lastName());
        assertThat(updated.status()).isEqualTo(original.status());
        assertThat(updated.groupId()).isEqualTo(original.groupId());
        assertThat(updated.createdAt()).isEqualTo(original.createdAt());
        assertThat(updated.approvedAt()).isEqualTo(original.approvedAt());
        assertThat(updated.version()).isEqualTo(original.version());
        assertThatThrownBy(() -> original.withLastAccess(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Last access");
    }
}
