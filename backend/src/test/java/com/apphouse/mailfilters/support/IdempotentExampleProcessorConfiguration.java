package com.apphouse.mailfilters.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Registra el procesador de ejemplo idempotente en el catálogo de los contextos de integración
 * que lo importan.
 */
@TestConfiguration
public class IdempotentExampleProcessorConfiguration {

    @Bean
    public IdempotentExampleProcessor idempotentExampleProcessor() {
        return new IdempotentExampleProcessor();
    }
}
