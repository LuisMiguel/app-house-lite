package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Entidad JPA de {@code mail_attachment}. Solo existe en infraestructura.
 */
@Entity
@Table(name = "mail_attachment")
public class MailAttachmentJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false)
    private Long messageId;

    @Column(name = "part_id", nullable = false, length = 255)
    private String partId;

    @Column(name = "gmail_attachment_id", length = 500)
    private String gmailAttachmentId;

    @Column(name = "filename", length = 500)
    private String filename;

    @Column(name = "mime_type", length = 255)
    private String mimeType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "sha256", length = 64, columnDefinition = "char(64)")
    private String sha256;

    @Column(name = "local_path", length = 1000)
    private String localPath;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private MailAttachmentStatus status;

    @Column(name = "downloaded_at")
    private Instant downloadedAt;

    @Column(name = "error_reason", length = 500)
    private String errorReason;

    protected MailAttachmentJpaEntity() {
        // Requerido por JPA
    }

    public MailAttachmentJpaEntity(
            Long id,
            Long messageId,
            String partId,
            String gmailAttachmentId,
            String filename,
            String mimeType,
            long sizeBytes,
            String sha256,
            String localPath,
            MailAttachmentStatus status,
            Instant downloadedAt,
            String errorReason) {
        this.id = id;
        this.messageId = messageId;
        this.partId = partId;
        this.gmailAttachmentId = gmailAttachmentId;
        this.filename = filename;
        this.mimeType = mimeType;
        this.sizeBytes = sizeBytes;
        this.sha256 = sha256;
        this.localPath = localPath;
        this.status = status;
        this.downloadedAt = downloadedAt;
        this.errorReason = errorReason;
    }

    public Long getId() {
        return id;
    }

    public Long getMessageId() {
        return messageId;
    }

    public String getPartId() {
        return partId;
    }

    public String getGmailAttachmentId() {
        return gmailAttachmentId;
    }

    public String getFilename() {
        return filename;
    }

    public String getMimeType() {
        return mimeType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getSha256() {
        return sha256;
    }

    public String getLocalPath() {
        return localPath;
    }

    public MailAttachmentStatus getStatus() {
        return status;
    }

    public Instant getDownloadedAt() {
        return downloadedAt;
    }

    public String getErrorReason() {
        return errorReason;
    }
}
