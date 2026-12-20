package com.apphouse.users.infrastructure.bootstrap;

import com.apphouse.users.domain.port.in.InitialAdminUseCase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Wiring del runner de arranque del administrador inicial.
 */
@Configuration
public class InitialAdminConfiguration {

    @Bean
    public InitialAdminRunner initialAdminRunner(
            InitialAdminUseCase initialAdminUseCase,
            PlatformTransactionManager transactionManager,
            @Value("${app.initial-admin-email:}") String initialAdminEmail) {
        return new InitialAdminRunner(initialAdminUseCase, transactionManager, initialAdminEmail);
    }
}
