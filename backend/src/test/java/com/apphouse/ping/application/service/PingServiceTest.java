package com.apphouse.ping.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.ping.domain.model.PingStatus;
import org.junit.jupiter.api.Test;

class PingServiceTest {

    private final PingService service = new PingService();

    @Test
    void pingReturnsOk() {
        assertThat(service.ping()).isEqualTo(PingStatus.OK);
    }

    @Test
    void pingIsDeterministic() {
        assertThat(service.ping()).isEqualTo(service.ping());
    }
}
