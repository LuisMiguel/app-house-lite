package com.apphouse.auth.infrastructure.events;

import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;

/**
 * Adaptador no-op del puerto de eventos de acceso hasta HIST-008. No escribe logs ni datos
 * personales.
 */
public class NoOpAccessEventPublisher implements AccessEventPublisher {

    @Override
    public void publish(AccessEvent event) {
        // No-op intencional: la persistencia de eventos de acceso corresponde a HIST-008.
    }
}
