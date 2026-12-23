package com.apphouse.users.infrastructure.persistence;

import com.apphouse.users.domain.model.UserStatus;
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
 * Entidad JPA del usuario. Solo existe en infraestructura; el dominio usa {@code User}.
 */
@Entity
@Table(name = "app_user")
public class UserJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email", nullable = false, length = 320)
    private String email;

    @Column(name = "first_name", nullable = false, length = 120)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 200)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private UserStatus status;

    @Column(name = "group_id")
    private Long groupId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "last_access_at")
    private Instant lastAccessAt;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    protected UserJpaEntity() {
        // Requerido por JPA
    }

    public UserJpaEntity(
            Long id,
            String email,
            String firstName,
            String lastName,
            UserStatus status,
            Long groupId,
            Instant createdAt,
            Instant approvedAt,
            Instant lastAccessAt) {
        this(id, email, firstName, lastName, status, groupId, createdAt, approvedAt,
                lastAccessAt, 0);
    }

    public UserJpaEntity(
            Long id,
            String email,
            String firstName,
            String lastName,
            UserStatus status,
            Long groupId,
            Instant createdAt,
            Instant approvedAt,
            Instant lastAccessAt,
            int version) {
        this.id = id;
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.status = status;
        this.groupId = groupId;
        this.createdAt = createdAt;
        this.approvedAt = approvedAt;
        this.lastAccessAt = lastAccessAt;
        this.version = version;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public UserStatus getStatus() {
        return status;
    }

    public Long getGroupId() {
        return groupId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public Instant getLastAccessAt() {
        return lastAccessAt;
    }

    public int getVersion() {
        return version;
    }
}
