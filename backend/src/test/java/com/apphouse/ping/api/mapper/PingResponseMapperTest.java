package com.apphouse.ping.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.ping.api.dto.PingResponse;
import com.apphouse.ping.domain.model.PingStatus;
import org.junit.jupiter.api.Test;

class PingResponseMapperTest {

    private final PingResponseMapper mapper = new PingResponseMapper();

    @Test
    void mapsOkStatusToOkValue() {
        PingResponse response = mapper.toResponse(PingStatus.OK);

        assertThat(response.status()).isEqualTo("ok");
    }

    @Test
    void mapsEveryStatusToItsValue() {
        for (PingStatus status : PingStatus.values()) {
            assertThat(mapper.toResponse(status).status()).isEqualTo(status.value());
        }
    }
}
