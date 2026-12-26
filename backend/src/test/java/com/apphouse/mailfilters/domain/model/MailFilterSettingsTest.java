package com.apphouse.mailfilters.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class MailFilterSettingsTest {

    @Test
    void exposesDefaultsWhenRawValuesAreBlank() {
        assertThat(MailFilterSettings.from(null, null, null))
                .isEqualTo(new MailFilterSettings(
                        5, 200, Duration.ofMillis(100)));
        assertThat(MailFilterSettings.from("  ", "", " "))
                .isEqualTo(new MailFilterSettings(
                        5, 200, Duration.ofMillis(100)));
        assertThat(MailFilterSettings.DEFAULT_MIN_PERIODICITY_MINUTES).isEqualTo(5);
        assertThat(MailFilterSettings.DEFAULT_REGEX_MAX_LENGTH).isEqualTo(200);
        assertThat(MailFilterSettings.DEFAULT_REGEX_TIMEOUT)
                .isEqualTo(Duration.ofMillis(100));
    }

    @Test
    void parsesValidRawValuesAndDurations() {
        MailFilterSettings settings = MailFilterSettings.from(" 1 ", " 1 ", " 500ms ");
        assertThat(settings.minPeriodicityMinutes()).isEqualTo(1);
        assertThat(settings.regexMaxLength()).isEqualTo(1);
        assertThat(settings.regexTimeout()).isEqualTo(Duration.ofMillis(500));

        assertThat(MailFilterSettings.from("10", "300", "2s").regexTimeout())
                .isEqualTo(Duration.ofSeconds(2));
        assertThat(MailFilterSettings.from("10", "300", "3m").regexTimeout())
                .isEqualTo(Duration.ofMinutes(3));
        assertThat(MailFilterSettings.from("10", "300", "1h").regexTimeout())
                .isEqualTo(Duration.ofHours(1));
        assertThat(MailFilterSettings.from("10", "300", "1d").regexTimeout())
                .isEqualTo(Duration.ofDays(1));
        assertThat(MailFilterSettings.from("10", "300", "PT0.25S").regexTimeout())
                .isEqualTo(Duration.ofMillis(250));
    }

    @Test
    void rejectsInvalidValuesNamingPropertyWithoutEchoingValue() {
        assertThatThrownBy(() -> MailFilterSettings.from("abc", "200", "100ms"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mail-filters.min-periodicity-minutes")
                .hasMessageContaining("APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES")
                .hasMessageNotContaining("abc");
        assertThatThrownBy(() -> MailFilterSettings.from("0", "200", "100ms"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES");
        assertThatThrownBy(() -> MailFilterSettings.from("5", "not-a-number", "100ms"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mail-filters.regex.max-length")
                .hasMessageContaining("APP_MAIL_FILTERS_REGEX_MAX_LENGTH")
                .hasMessageNotContaining("not-a-number");
        assertThatThrownBy(() -> MailFilterSettings.from("5", "0", "100ms"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_REGEX_MAX_LENGTH");
        assertThatThrownBy(() -> MailFilterSettings.from("5", "200", "bad-time"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mail-filters.regex.timeout")
                .hasMessageContaining("APP_MAIL_FILTERS_REGEX_TIMEOUT")
                .hasMessageNotContaining("bad-time");
        for (String invalidTimeout : new String[] {"0ms", "0s", "-1s", "10x", "10"}) {
            assertThatThrownBy(() -> MailFilterSettings.from("5", "200", invalidTimeout))
                    .as("timeout inválido %s", invalidTimeout)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("APP_MAIL_FILTERS_REGEX_TIMEOUT")
                    .hasMessageNotContaining(invalidTimeout);
        }
    }

    @Test
    void canonicalConstructorValidatesFields() {
        assertThatThrownBy(() -> new MailFilterSettings(0, 200, Duration.ofMillis(100)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES");
        assertThatThrownBy(() -> new MailFilterSettings(5, 0, Duration.ofMillis(100)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_REGEX_MAX_LENGTH");
        assertThatThrownBy(() -> new MailFilterSettings(5, 200, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_REGEX_TIMEOUT");
        assertThatThrownBy(() -> new MailFilterSettings(5, 200, Duration.ZERO))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_REGEX_TIMEOUT");
        assertThatThrownBy(() -> new MailFilterSettings(5, 200, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_REGEX_TIMEOUT");
    }
}
