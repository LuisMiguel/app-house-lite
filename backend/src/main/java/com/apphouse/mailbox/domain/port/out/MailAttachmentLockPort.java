package com.apphouse.mailbox.domain.port.out;

import java.util.Optional;

/**
 * Puerto de bloqueos distribuidos por cuenta y por adjunto para descarga y retención.
 */
public interface MailAttachmentLockPort {

    Optional<MailAttachmentLock> tryLockAccount(Long accountId);

    Optional<MailAttachmentLock> tryLockAttachment(Long attachmentId);
}
