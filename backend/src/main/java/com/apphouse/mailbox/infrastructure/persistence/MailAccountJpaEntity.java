package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailAccountStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * Entidad JPA de {@code mail_account}. Solo existe en infraestructura; el dominio usa
 * {@code MailAccount}.
 */
@Entity
@Table(name = "mail_account")
public class MailAccountJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "email", length = 320)
    private String email;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private MailAccountStatus status;

    @Column(name = "refresh_token_encrypted", columnDefinition = "text")
    private String refreshTokenEncrypted;

    @Column(name = "connected_at")
    private Instant connectedAt;

    @Column(name = "last_error_at")
    private Instant lastErrorAt;

    @Column(name = "last_error_message", length = 500)
    private String lastErrorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    protected MailAccountJpaEntity() {
        // Requerido por JPA
    }

    public MailAccountJpaEntity(
            Long id,
            String name,
            String email,
            String description,
            Long groupId,
            MailAccountStatus status,
            String refreshTokenEncrypted,
            Instant connectedAt,
            Instant lastErrorAt,
            String lastErrorMessage,
            Instant createdAt,
            int version) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.description = description;
        this.groupId = groupId;
        this.status = status;
        this.refreshTokenEncrypted = refreshTokenEncrypted;
        this.connectedAt = connectedAt;
        this.lastErrorAt = lastErrorAt;
        this.lastErrorMessage = lastErrorMessage;
        this.createdAt = createdAt;
        this.version = version;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getDescription() {
        return description;
    }

    public Long getGroupId() {
        return groupId;
    }

    public MailAccountStatus getStatus() {
        return status;
    }

    public String getRefreshTokenEncrypted() {
        return refreshTokenEncrypted;
    }

    public Instant getConnectedAt() {
        return connectedAt;
    }

    public Instant getLastErrorAt() {
        return lastErrorAt;
    }

    public String getLastErrorMessage() {
        return lastErrorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public int getVersion() {
        return version;
    }
}
