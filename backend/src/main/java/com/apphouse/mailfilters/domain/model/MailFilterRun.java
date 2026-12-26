package com.apphouse.mailfilters.domain.model;

import java.time.Instant;

/**
 * Ejecución (run) de un filtro de correo: programada o manual. Mientras está en curso
 * {@code finishedAt} y {@code result} son nulos; al terminar se fijan ambos. Java puro.
 */
public record MailFilterRun(
        Long id,
        Long filterId,
        Instant startedAt,
        Instant finishedAt,
        MailFilterRunTrigger trigger,
        Long actorId,
        int processedCount,
        int errorCount,
        MailFilterRunResult result) {

    public MailFilterRun {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter run filterId must not be null");
        }
        if (startedAt == null) {
            throw new IllegalArgumentException("Mail filter run startedAt must not be null");
        }
        if (trigger == null) {
            throw new IllegalArgumentException("Mail filter run trigger must not be null");
        }
        if (trigger == MailFilterRunTrigger.SCHEDULED && actorId != null) {
            throw new IllegalArgumentException(
                    "Scheduled mail filter run must not have an actorId");
        }
        if (trigger == MailFilterRunTrigger.MANUAL && actorId == null) {
            throw new IllegalArgumentException("Manual mail filter run requires an actorId");
        }
        if (processedCount < 0) {
            throw new IllegalArgumentException(
                    "Mail filter run processedCount must be greater than or equal to 0");
        }
        if (errorCount < 0) {
            throw new IllegalArgumentException(
                    "Mail filter run errorCount must be greater than or equal to 0");
        }
        if (errorCount > processedCount) {
            throw new IllegalArgumentException(
                    "Mail filter run errorCount must not exceed processedCount");
        }
        if ((finishedAt == null) != (result == null)) {
            throw new IllegalArgumentException(
                    "Mail filter run finishedAt and result must be both null or both set");
        }
    }

    public static MailFilterRun start(
            Long filterId, MailFilterRunTrigger trigger, Long actorId, Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("Mail filter run timestamp must not be null");
        }
        return new MailFilterRun(
                null, filterId, now, null, trigger, actorId, 0, 0, null);
    }

    public MailFilterRun finish(Instant now, int newProcessedCount, int newErrorCount) {
        if (now == null) {
            throw new IllegalArgumentException("Mail filter run timestamp must not be null");
        }
        return new MailFilterRun(
                id, filterId, startedAt, now, trigger, actorId, newProcessedCount, newErrorCount,
                resultFor(newProcessedCount, newErrorCount));
    }

    public MailFilterRun finishAborted(Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("Mail filter run timestamp must not be null");
        }
        return new MailFilterRun(
                id, filterId, startedAt, now, trigger, actorId, processedCount, errorCount,
                MailFilterRunResult.FAILED);
    }

    private static MailFilterRunResult resultFor(int processed, int errors) {
        if (errors == 0) {
            return MailFilterRunResult.SUCCESS;
        }
        if (processed > errors) {
            return MailFilterRunResult.PARTIAL;
        }
        return MailFilterRunResult.FAILED;
    }
}
