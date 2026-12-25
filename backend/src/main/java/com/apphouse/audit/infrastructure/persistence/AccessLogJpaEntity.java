package com.apphouse.audit.infrastructure.persistence;

import com.apphouse.audit.domain.model.AccessLogType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Entidad JPA de {@code access_log}. Solo infraestructura; nunca se expone en la API.
 */
@Entity
@Table(name = "access_log")
public class AccessLogJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "email", length = 320)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 64)
    private AccessLogType eventType;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "ip", length = 45)
    private String ip;

    @Column(name = "user_agent", length = 512)
    private String userAgent;

    protected AccessLogJpaEntity() {
        // Requerido por JPA
    }

    public AccessLogJpaEntity(
            Long id,
            Long userId,
            String email,
            AccessLogType eventType,
            Instant occurredAt,
            String ip,
            String userAgent) {
        this.id = id;
        this.userId = userId;
        this.email = email;
        this.eventType = eventType;
        this.occurredAt = occurredAt;
        this.ip = ip;
        this.userAgent = userAgent;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public AccessLogType getEventType() {
        return eventType;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getIp() {
        return ip;
    }

    public String getUserAgent() {
        return userAgent;
    }
}
