package com.apphouse.ping.api;

import com.apphouse.ping.api.dto.PingResponse;
import com.apphouse.ping.api.mapper.PingResponseMapper;
import com.apphouse.ping.domain.port.in.PingUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST del dominio de ping. Sin lógica de negocio.
 */
@RestController
@RequestMapping("/api/v1")
public class PingController {

    private final PingUseCase pingUseCase;
    private final PingResponseMapper mapper;

    public PingController(PingUseCase pingUseCase, PingResponseMapper mapper) {
        this.pingUseCase = pingUseCase;
        this.mapper = mapper;
    }

    @Operation(summary = "Comprobar disponibilidad del backend", tags = "ping")
    @ApiResponse(
            responseCode = "200",
            description = "Backend disponible",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = PingResponse.class)))
    @GetMapping(value = "/ping", produces = MediaType.APPLICATION_JSON_VALUE)
    public PingResponse ping() {
        return mapper.toResponse(pingUseCase.ping());
    }
}
