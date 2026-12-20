package com.apphouse.ping.domain.port.in;

import com.apphouse.ping.domain.model.PingStatus;

/**
 * Puerto de entrada del caso de uso de ping. Java puro: sin dependencias de framework.
 */
public interface PingUseCase {

    PingStatus ping();
}
