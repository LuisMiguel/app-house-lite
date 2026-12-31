package com.apphouse.mailfilters.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Entidad JPA de {@code mail_filter}. Los criterios se persisten como JSONB en {@code criteria}.
 * Solo existe en infraestructura; el dominio usa
 * {@link com.apphouse.mailfilters.domain.model.MailFilter}.
 */
@Entity
@Table(name = "mail_filter")
public class MailFilterJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "criteria", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> criteria;

    @Column(name = "processor_code", nullable = false, length = 64)
    private String processorCode;

    @Column(name = "processor_password_encrypted", columnDefinition = "text")
    private String processorPasswordEncrypted;

    @Column(name = "periodicity_minutes", nullable = false)
    private int periodicityMinutes;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "deleted", nullable = false)
    private boolean deleted;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    protected MailFilterJpaEntity() {
        // Requerido por JPA
    }

    public MailFilterJpaEntity(
            Long id,
            Long accountId,
            String name,
            String description,
            Map<String, Object> criteria,
            String processorCode,
            String processorPasswordEncrypted,
            int periodicityMinutes,
            boolean active,
            boolean deleted,
            Instant createdAt,
            int version) {
        this.id = id;
        this.accountId = accountId;
        this.name = name;
        this.description = description;
        this.criteria = criteria;
        this.processorCode = processorCode;
        this.processorPasswordEncrypted = processorPasswordEncrypted;
        this.periodicityMinutes = periodicityMinutes;
        this.active = active;
        this.deleted = deleted;
        this.createdAt = createdAt;
        this.version = version;
    }

    public Long getId() {
        return id;
    }

    public Long getAccountId() {
        return accountId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Map<String, Object> getCriteria() {
        return criteria;
    }

    public String getProcessorCode() {
        return processorCode;
    }

    public String getProcessorPasswordEncrypted() {
        return processorPasswordEncrypted;
    }

    public int getPeriodicityMinutes() {
        return periodicityMinutes;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public int getVersion() {
        return version;
    }
}
