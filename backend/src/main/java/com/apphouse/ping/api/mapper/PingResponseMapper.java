package com.apphouse.ping.api.mapper;

import com.apphouse.ping.api.dto.PingResponse;
import com.apphouse.ping.domain.model.PingStatus;
import org.springframework.stereotype.Component;

/**
 * Mapeo de dominio a DTO de la API. Bean sin estado para inyección por constructor.
 */
@Component
public class PingResponseMapper {

    public PingResponse toResponse(PingStatus status) {
        return new PingResponse(status.value());
    }
}
