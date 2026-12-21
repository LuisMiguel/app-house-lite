package com.apphouse.auth.infrastructure.events;

import static org.assertj.core.api.Assertions.assertThatCode;

import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.model.AccessEventOutcome;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class NoOpAccessEventPublisherTest {

    @Test
    void publishDoesNothingAndNeverFails() {
        NoOpAccessEventPublisher publisher = new NoOpAccessEventPublisher();
        AccessEvent event = new AccessEvent(
                "ada@gmail.com", AccessEventOutcome.SUCCESS, null, Instant.now());

        assertThatCode(() -> publisher.publish(event)).doesNotThrowAnyException();
        assertThatCode(() -> publisher.publish(null)).doesNotThrowAnyException();
    }
}
