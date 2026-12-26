package com.apphouse.mailfilters.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class MailFilterExecutionSettingsTest {

    @Test
    void exposesDefaultsWhenRawValuesAreBlank() {
        MailFilterExecutionSettings defaults = MailFilterExecutionSettings.from(null, null, null);

        assertThat(defaults).isEqualTo(new MailFilterExecutionSettings(
                5, Duration.ofMinutes(5), Duration.ofHours(24)));
        assertThat(MailFilterExecutionSettings.from(" ", "", " ")).isEqualTo(defaults);
        assertThat(MailFilterExecutionSettings.DEFAULT_MAX_ATTEMPTS).isEqualTo(5);
        assertThat(MailFilterExecutionSettings.DEFAULT_RETRY_BASE_DELAY)
                .isEqualTo(Duration.ofMinutes(5));
        assertThat(MailFilterExecutionSettings.DEFAULT_RETRY_MAX_DELAY)
                .isEqualTo(Duration.ofHours(24));
    }

    @Test
    void parsesValidRawValuesAndDurationFormats() {
        MailFilterExecutionSettings settings =
                MailFilterExecutionSettings.from(" 3 ", " 30s ", " 2h ");
        assertThat(settings.maxAttempts()).isEqualTo(3);
        assertThat(settings.retryBaseDelay()).isEqualTo(Duration.ofSeconds(30));
        assertThat(settings.retryMaxDelay()).isEqualTo(Duration.ofHours(2));

        assertThat(MailFilterExecutionSettings.from("5", "500ms", "1d").retryBaseDelay())
                .isEqualTo(Duration.ofMillis(500));
        assertThat(MailFilterExecutionSettings.from("5", "1m", "PT30M").retryMaxDelay())
                .isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    void delayForAttemptGrowsExponentiallyAndCapsAtMax() {
        MailFilterExecutionSettings settings = new MailFilterExecutionSettings(
                10, Duration.ofMinutes(5), Duration.ofMinutes(20));

        assertThat(settings.delayForAttempt(1)).isEqualTo(Duration.ofMinutes(5));
        assertThat(settings.delayForAttempt(2)).isEqualTo(Duration.ofMinutes(10));
        assertThat(settings.delayForAttempt(3)).isEqualTo(Duration.ofMinutes(20));
        assertThat(settings.delayForAttempt(4)).isEqualTo(Duration.ofMinutes(20));
        assertThat(settings.delayForAttempt(1000)).isEqualTo(Duration.ofMinutes(20));
        assertThat(settings.delayForAttempt(Integer.MAX_VALUE))
                .isEqualTo(Duration.ofMinutes(20));
    }

    @Test
    void delayForAttemptProtectsAgainstOverflow() {
        MailFilterExecutionSettings settings = new MailFilterExecutionSettings(
                100, Duration.ofSeconds(1), Duration.ofDays(365));
        assertThat(settings.delayForAttempt(63)).isEqualTo(Duration.ofDays(365));

        MailFilterExecutionSettings tinyBase = new MailFilterExecutionSettings(
                100, Duration.ofNanos(1), Duration.ofDays(1));
        assertThat(tinyBase.delayForAttempt(100)).isEqualTo(Duration.ofDays(1));
        assertThatThrownBy(() -> settings.delayForAttempt(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> settings.delayForAttempt(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidValuesNamingPropertyWithoutEchoingValue() {
        assertThatThrownBy(() -> MailFilterExecutionSettings.from("abc", "5m", "24h"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mail-filters.execution.max-attempts")
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS")
                .hasMessageNotContaining("abc");
        assertThatThrownBy(() -> MailFilterExecutionSettings.from("0", "5m", "24h"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS");
        assertThatThrownBy(() -> MailFilterExecutionSettings.from("5", "bad-delay", "24h"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mail-filters.execution.retry-base-delay")
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY")
                .hasMessageNotContaining("bad-delay");
        assertThatThrownBy(() -> MailFilterExecutionSettings.from("5", "5m", "not-a-duration"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mail-filters.execution.retry-max-delay")
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY")
                .hasMessageNotContaining("not-a-duration");
        for (String invalid : new String[] {"0ms", "0s", "-1s", "10x", "10"}) {
            assertThatThrownBy(() -> MailFilterExecutionSettings.from("5", invalid, "24h"))
                    .as("base inválida %s", invalid)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY")
                    .hasMessageNotContaining(invalid);
            assertThatThrownBy(() -> MailFilterExecutionSettings.from("5", "5m", invalid))
                    .as("máxima inválida %s", invalid)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY")
                    .hasMessageNotContaining(invalid);
        }
        assertThatThrownBy(() -> MailFilterExecutionSettings.from("5", "2h", "1h"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY")
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY");
    }

    @Test
    void canonicalConstructorValidatesFields() {
        assertThatThrownBy(() -> new MailFilterExecutionSettings(
                0, Duration.ofMinutes(5), Duration.ofHours(24)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS");
        assertThatThrownBy(() -> new MailFilterExecutionSettings(
                5, null, Duration.ofHours(24)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY");
        assertThatThrownBy(() -> new MailFilterExecutionSettings(
                5, Duration.ZERO, Duration.ofHours(24)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY");
        assertThatThrownBy(() -> new MailFilterExecutionSettings(
                5, Duration.ofSeconds(-1), Duration.ofHours(24)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY");
        assertThatThrownBy(() -> new MailFilterExecutionSettings(
                5, Duration.ofMinutes(5), null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY");
        assertThatThrownBy(() -> new MailFilterExecutionSettings(
                5, Duration.ofMinutes(5), Duration.ZERO))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY");
        assertThatThrownBy(() -> new MailFilterExecutionSettings(
                5, Duration.ofMinutes(5), Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY");
        assertThatThrownBy(() -> new MailFilterExecutionSettings(
                5, Duration.ofHours(2), Duration.ofHours(1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY");
    }
}
