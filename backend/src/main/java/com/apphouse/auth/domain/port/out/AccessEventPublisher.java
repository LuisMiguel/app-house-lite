package com.apphouse.auth.domain.port.out;

import com.apphouse.auth.domain.model.AccessEvent;

/**
 * Puerto de publicación de eventos de acceso. Su implementación inicial es no-op;
 * HIST-008 podrá sustituirla por un adaptador de persistencia.
 */
public interface AccessEventPublisher {

    void publish(AccessEvent event);
}
