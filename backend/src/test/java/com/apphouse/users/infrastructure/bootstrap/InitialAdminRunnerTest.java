package com.apphouse.users.infrastructure.bootstrap;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.apphouse.users.domain.model.InitialAdminException;
import com.apphouse.users.domain.port.in.InitialAdminUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

class InitialAdminRunnerTest {

    private final InitialAdminUseCase useCase = mock(InitialAdminUseCase.class);
    private final PlatformTransactionManager transactionManager =
            mock(PlatformTransactionManager.class);
    private final TransactionStatus status = new SimpleTransactionStatus();

    @BeforeEach
    void setUp() {
        given(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .willReturn(status);
    }

    @Test
    void runsBootstrapInsideTransactionAndCommits() {
        InitialAdminRunner runner =
                new InitialAdminRunner(useCase, transactionManager, "admin@example.com");

        runner.run(null);

        verify(useCase).ensureInitialAdmin("admin@example.com");
        verify(transactionManager).commit(status);
        verify(transactionManager, never()).rollback(status);
    }

    @Test
    void rollsBackTransactionAndPropagatesFailure() {
        willThrow(new InitialAdminException("APP_INITIAL_ADMIN_EMAIL is required"))
                .given(useCase).ensureInitialAdmin("admin@example.com");
        InitialAdminRunner runner =
                new InitialAdminRunner(useCase, transactionManager, "admin@example.com");

        assertThatThrownBy(() -> runner.run(null))
                .isInstanceOf(InitialAdminException.class)
                .hasMessageContaining("APP_INITIAL_ADMIN_EMAIL");

        verify(transactionManager).rollback(status);
        verify(transactionManager, never()).commit(status);
    }
}
