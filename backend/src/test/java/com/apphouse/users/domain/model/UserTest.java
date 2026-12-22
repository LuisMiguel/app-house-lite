package com.apphouse.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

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
}
