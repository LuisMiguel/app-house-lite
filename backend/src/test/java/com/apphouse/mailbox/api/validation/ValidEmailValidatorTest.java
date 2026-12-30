package com.apphouse.mailbox.api.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ValidEmailValidatorTest {

    private final ValidEmailValidator validator = new ValidEmailValidator();

    @Test
    void acceptsValidEmailsAndDefersNullAndBlankToRequiredConstraint() {
        assertThat(validator.isValid("user@example.com", null)).isTrue();
        assertThat(validator.isValid("  USER+tag@Sub.Example.co  ", null)).isTrue();
        assertThat(validator.isValid(null, null)).isTrue();
        assertThat(validator.isValid("   ", null)).isTrue();
    }

    @Test
    void rejectsEmailsWithInvalidFormatUsingDomainRule() {
        assertThat(validator.isValid("no-at-sign", null)).isFalse();
        assertThat(validator.isValid("@example.com", null)).isFalse();
        assertThat(validator.isValid("user@", null)).isFalse();
        assertThat(validator.isValid("user@@example.com", null)).isFalse();
        assertThat(validator.isValid("user @example.com", null)).isFalse();
        assertThat(validator.isValid("user@localhost", null)).isFalse();
    }
}
