package com.apphouse.users.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpUserNotificationAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final User PENDING = new User(
            9L, "new.user@example.com", "Ada", "Lovelace", UserStatus.PENDING, null,
            NOW, null, null);
    private static final User ADMIN = new User(
            10L, "admin@example.com", "Admin", "Root", UserStatus.APPROVED, 1L,
            NOW, NOW, null);

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final SmtpUserNotificationAdapter adapter =
            new SmtpUserNotificationAdapter(mailSender, "no-reply@apphouse.local");

    @Test
    void sendsApprovalNoticeToUserEmail() {
        adapter.sendApprovalNotice(new User(
                9L, "new.user@example.com", "Ada", "Lovelace", UserStatus.APPROVED, 1L,
                NOW, NOW, null));

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertThat(message.getFrom()).isEqualTo("no-reply@apphouse.local");
        assertThat(message.getTo()).containsExactly("new.user@example.com");
        assertThat(message.getSubject()).contains("aprobado");
        assertThat(message.getText()).contains("Ada").contains("forma parte");
    }

    @Test
    void sendsPendingNoticeToDistinctAdminRecipients() {
        User admin2 = new User(
                11L, "admin2@example.com", "Admin", "Two", UserStatus.APPROVED, 1L,
                NOW, NOW, null);
        User duplicate = new User(
                12L, "admin@example.com", "Admin", "Dup", UserStatus.APPROVED, 1L,
                NOW, NOW, null);

        adapter.sendPendingUserNotice(PENDING, List.of(ADMIN, admin2, duplicate));

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertThat(message.getFrom()).isEqualTo("no-reply@apphouse.local");
        assertThat(message.getTo()).containsExactly("admin@example.com", "admin2@example.com");
        assertThat(message.getSubject()).contains("pendiente");
        assertThat(message.getText())
                .contains("new.user@example.com")
                .contains("Ada")
                .contains("Lovelace");
    }

    @Test
    void skipsNoticeWhenNoRecipientsOrNoPendingUser() {
        User noEmail = mock(User.class);
        given(noEmail.email()).willReturn(null);
        adapter.sendPendingUserNotice(PENDING, List.of());
        adapter.sendPendingUserNotice(PENDING, null);
        adapter.sendPendingUserNotice(PENDING, Arrays.asList(null, null));
        adapter.sendPendingUserNotice(null, List.of(ADMIN));
        adapter.sendApprovalNotice(null);
        adapter.sendApprovalNotice(noEmail);

        verifyNoInteractions(mailSender);
    }

    @Test
    void catchesSendFailureAndLogsTypeAndUserIdWithoutEmailsOrBody() {
        Logger logger = (Logger) LoggerFactory.getLogger(SmtpUserNotificationAdapter.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            doThrow(new MailSendException("smtp down"))
                    .when(mailSender).send(any(SimpleMailMessage.class));

            assertThatCode(() -> adapter.sendApprovalNotice(PENDING)).doesNotThrowAnyException();
            assertThatCode(() -> adapter.sendPendingUserNotice(PENDING, List.of(ADMIN)))
                    .doesNotThrowAnyException();

            assertThat(appender.list).hasSize(2);
            assertThat(appender.list.get(0).getFormattedMessage())
                    .contains("approval")
                    .contains("userId=9")
                    .doesNotContain("new.user@example.com")
                    .doesNotContain("forma parte");
            assertThat(appender.list.get(1).getFormattedMessage())
                    .contains("pending")
                    .contains("userId=9")
                    .doesNotContain("admin@example.com")
                    .doesNotContain("pendiente de aprobación");
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void validatesConstructorArguments() {
        assertThatThrownBy(() -> new SmtpUserNotificationAdapter(null, "from@example.com"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SmtpUserNotificationAdapter(mailSender, " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SmtpUserNotificationAdapter(mailSender, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
