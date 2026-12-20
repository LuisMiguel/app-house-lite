package com.apphouse.ping.infrastructure.config;

import com.apphouse.ping.application.service.PingService;
import com.apphouse.ping.domain.port.in.PingUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring de los beans del dominio de ping. Único lugar donde se declaran los casos de uso.
 */
@Configuration
public class PingConfiguration {

    @Bean
    public PingUseCase pingUseCase() {
        return new PingService();
    }
}
