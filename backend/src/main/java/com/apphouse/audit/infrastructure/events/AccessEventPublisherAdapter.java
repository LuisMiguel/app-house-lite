package com.apphouse.audit.infrastructure.events;

import com.apphouse.audit.application.service.AccessLogService;
import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Adaptador del puerto {@code AccessEventPublisher} de {@code auth} hacia el registro de accesos.
 * Cualquier fallo al traducir o persistir se captura y registra en el log de la aplicación sin
 * datos sensibles (solo tipo de evento y causa), sin propagarse (CA6).
 */
public class AccessEventPublisherAdapter implements AccessEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(AccessEventPublisherAdapter.class);

    private final AccessLogService accessLogService;

    public AccessEventPublisherAdapter(AccessLogService accessLogService) {
        this.accessLogService = accessLogService;
    }

    @Override
    public void publish(AccessEvent event) {
        AccessLogType type = null;
        try {
            type = AccessLogTypeMapper.toType(event);
            accessLogService.record(
                    type,
                    event == null ? null : event.email(),
                    event == null ? null : event.occurredAt(),
                    event == null ? null : event.ip(),
                    event == null ? null : event.userAgent());
        } catch (RuntimeException ex) {
            log.error(
                    "Failed to persist access log event type={} cause={} - {}",
                    type,
                    ex.getClass().getName(),
                    ex.getMessage());
        }
    }
}
