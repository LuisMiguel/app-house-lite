package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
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
 * Entidad JPA de {@code mail_filter_run}. Solo existe en infraestructura.
 */
@Entity
@Table(name = "mail_filter_run")
public class MailFilterRunJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "filter_id", nullable = false)
    private Long filterId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 16)
    private MailFilterRunTrigger trigger;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "processed_count", nullable = false)
    private int processedCount;

    @Column(name = "error_count", nullable = false)
    private int errorCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", length = 16)
    private MailFilterRunResult result;

    protected MailFilterRunJpaEntity() {
        // Requerido por JPA
    }

    public MailFilterRunJpaEntity(
            Long id,
            Long filterId,
            Instant startedAt,
            Instant finishedAt,
            MailFilterRunTrigger trigger,
            Long actorId,
            int processedCount,
            int errorCount,
            MailFilterRunResult result) {
        this.id = id;
        this.filterId = filterId;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.trigger = trigger;
        this.actorId = actorId;
        this.processedCount = processedCount;
        this.errorCount = errorCount;
        this.result = result;
    }

    public Long getId() {
        return id;
    }

    public Long getFilterId() {
        return filterId;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public MailFilterRunTrigger getTrigger() {
        return trigger;
    }

    public Long getActorId() {
        return actorId;
    }

    public int getProcessedCount() {
        return processedCount;
    }

    public int getErrorCount() {
        return errorCount;
    }

    public MailFilterRunResult getResult() {
        return result;
    }
}
