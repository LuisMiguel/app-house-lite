package com.apphouse.mailfilters.infrastructure.persistence;

import java.io.Serializable;
import java.util.Objects;

/**
 * Clave primaria compuesta de {@link MailFilterExecutionJpaEntity}: filtro y correo.
 */
public class MailFilterExecutionId implements Serializable {

    private Long filterId;
    private Long messageId;

    public MailFilterExecutionId() {
        // Requerido por JPA
    }

    public MailFilterExecutionId(Long filterId, Long messageId) {
        this.filterId = filterId;
        this.messageId = messageId;
    }

    public Long getFilterId() {
        return filterId;
    }

    public Long getMessageId() {
        return messageId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof MailFilterExecutionId that)) {
            return false;
        }
        return Objects.equals(filterId, that.filterId)
                && Objects.equals(messageId, that.messageId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(filterId, messageId);
    }
}
