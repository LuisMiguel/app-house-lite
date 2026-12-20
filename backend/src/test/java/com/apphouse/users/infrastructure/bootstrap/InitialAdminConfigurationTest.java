package com.apphouse.users.infrastructure.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.users.domain.port.in.InitialAdminUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

class InitialAdminConfigurationTest {

    @Test
    void createsRunnerBean() {
        InitialAdminConfiguration configuration = new InitialAdminConfiguration();

        InitialAdminRunner runner = configuration.initialAdminRunner(
                mock(InitialAdminUseCase.class),
                mock(PlatformTransactionManager.class),
                "admin@example.com");

        assertThat(runner).isNotNull();
    }
}
