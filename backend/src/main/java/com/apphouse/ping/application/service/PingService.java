package com.apphouse.ping.application.service;

import com.apphouse.ping.domain.model.PingStatus;
import com.apphouse.ping.domain.port.in.PingUseCase;

/**
 * Implementación del caso de uso de ping. Java puro: el bean se registra en
 * {@code PingConfiguration}, no mediante anotaciones de Spring.
 */
public class PingService implements PingUseCase {

    @Override
    public PingStatus ping() {
        return PingStatus.OK;
    }
}
