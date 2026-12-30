package com.apphouse.mailbox.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Entidad JPA de {@code mail_message}. Solo existe en infraestructura.
 */
@Entity
@Table(name = "mail_message")
public class MailMessageJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "gmail_message_id", nullable = false, length = 255)
    private String gmailMessageId;

    @Column(name = "thread_id", length = 255)
    private String threadId;

    @Column(name = "sender", length = 1000)
    private String sender;

    @Column(name = "recipients", nullable = false, columnDefinition = "text")
    private String recipients;

    @Column(name = "subject", length = 1000)
    private String subject;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "read_at", nullable = false)
    private Instant readAt;

    @Column(name = "has_attachments", nullable = false)
    private boolean hasAttachments;

    @Column(name = "snippet", length = 1000)
    private String snippet;

    protected MailMessageJpaEntity() {
        // Requerido por JPA
    }

    public MailMessageJpaEntity(
            Long id,
            Long accountId,
            String gmailMessageId,
            String threadId,
            String sender,
            String recipients,
            String subject,
            Instant receivedAt,
            Instant readAt,
            boolean hasAttachments,
            String snippet) {
        this.id = id;
        this.accountId = accountId;
        this.gmailMessageId = gmailMessageId;
        this.threadId = threadId;
        this.sender = sender;
        this.recipients = recipients;
        this.subject = subject;
        this.receivedAt = receivedAt;
        this.readAt = readAt;
        this.hasAttachments = hasAttachments;
        this.snippet = snippet;
    }

    public Long getId() {
        return id;
    }

    public Long getAccountId() {
        return accountId;
    }

    public String getGmailMessageId() {
        return gmailMessageId;
    }

    public String getThreadId() {
        return threadId;
    }

    public String getSender() {
        return sender;
    }

    public String getRecipients() {
        return recipients;
    }

    public String getSubject() {
        return subject;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public boolean isHasAttachments() {
        return hasAttachments;
    }

    public String getSnippet() {
        return snippet;
    }

    public void updateHasAttachments(boolean hasAttachments) {
        this.hasAttachments = hasAttachments;
    }
}
