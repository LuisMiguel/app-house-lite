package com.apphouse.users.infrastructure.notification;

import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.port.out.UserNotificationPort;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Adaptador SMTP de {@link UserNotificationPort} sobre la auto-configuración de Spring Boot Mail.
 * Los fallos de envío se capturan y se registran en el log sin propagarse, sin direcciones de
 * correo ni cuerpos.
 */
public class SmtpUserNotificationAdapter implements UserNotificationPort {

    private static final Logger log = LoggerFactory.getLogger(SmtpUserNotificationAdapter.class);

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpUserNotificationAdapter(JavaMailSender mailSender, String from) {
        this.mailSender = Objects.requireNonNull(mailSender, "mailSender must not be null");
        if (from == null || from.isBlank()) {
            throw new IllegalArgumentException("Sender address is required");
        }
        this.from = from;
    }

    @Override
    public void sendApprovalNotice(User user) {
        if (user == null || user.email() == null) {
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(user.email());
        message.setSubject("Acceso aprobado en app-house");
        message.setText("Hola " + user.firstName() + ",\n\n"
                + "Tu cuenta ya forma parte de la plataforma app-house.");
        send("approval", user.id(), message);
    }

    @Override
    public void sendPendingUserNotice(User pendingUser, List<User> adminRecipients) {
        if (pendingUser == null || adminRecipients == null || adminRecipients.isEmpty()) {
            return;
        }
        String[] recipients = adminRecipients.stream()
                .filter(Objects::nonNull)
                .map(User::email)
                .filter(Objects::nonNull)
                .distinct()
                .toArray(String[]::new);
        if (recipients.length == 0) {
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipients);
        message.setSubject("Nuevo usuario pendiente de aprobación en app-house");
        message.setText("El usuario " + pendingUser.email() + " (" + pendingUser.firstName() + " "
                + pendingUser.lastName() + ") está pendiente de aprobación.");
        send("pending", pendingUser.id(), message);
    }

    private void send(String type, Long userId, SimpleMailMessage message) {
        try {
            mailSender.send(message);
        } catch (RuntimeException ex) {
            log.warn("Mail notification failed: type={} userId={} error={}",
                    type, userId, ex.getClass().getName());
        }
    }
}
