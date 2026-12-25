package com.apphouse.audit.application.service;

import com.apphouse.audit.domain.model.AccessLogEntry;
import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.audit.domain.port.out.AccessLogRepository;
import com.apphouse.users.domain.model.InvalidEmailException;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

/**
 * Registra eventos de acceso: normaliza el email, resuelve el {@code user_id} actual si existe y
 * trunca IP y user agent a los tamaños de columna. Java puro.
 */
public class AccessLogService {

    private static final int MAX_EMAIL_LENGTH = 320;
    private static final int MAX_IP_LENGTH = 45;
    private static final int MAX_USER_AGENT_LENGTH = 512;

    private final AccessLogRepository accessLogRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public AccessLogService(
            AccessLogRepository accessLogRepository,
            UserRepository userRepository,
            Clock clock) {
        this.accessLogRepository = Objects.requireNonNull(
                accessLogRepository, "accessLogRepository must not be null");
        this.userRepository = Objects.requireNonNull(
                userRepository, "userRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public void record(
            AccessLogType type,
            String rawEmail,
            Instant occurredAt,
            String ip,
            String userAgent) {
        if (type == null) {
            throw new IllegalArgumentException("Access log type is required");
        }
        String storedEmail = null;
        Long userId = null;
        if (rawEmail != null && !rawEmail.isBlank()) {
            String lowered = rawEmail.trim().toLowerCase(Locale.ROOT);
            try {
                storedEmail = truncate(User.normalizeEmail(lowered), MAX_EMAIL_LENGTH);
                userId = userRepository.findByEmail(storedEmail)
                        .map(User::id)
                        .orElse(null);
            } catch (InvalidEmailException ex) {
                storedEmail = truncate(lowered, MAX_EMAIL_LENGTH);
            }
        }
        Instant at = occurredAt == null ? clock.instant() : occurredAt;
        accessLogRepository.save(new AccessLogEntry(
                null,
                userId,
                storedEmail,
                type,
                at,
                truncate(ip, MAX_IP_LENGTH),
                truncate(userAgent, MAX_USER_AGENT_LENGTH)));
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }
}
