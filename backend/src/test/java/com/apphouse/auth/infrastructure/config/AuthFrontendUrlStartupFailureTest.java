package com.apphouse.auth.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.users.domain.port.out.UserNotificationPort;
import com.apphouse.users.domain.port.out.UserRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * Verifica que fuera del perfil local el arranque falla si falta {@code app.auth.frontend-url}
 * ({@code APP_FRONTEND_URL}).
 */
class AuthFrontendUrlStartupFailureTest {

    private static ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(AuthConfiguration.class)
                .withBean(UserRepository.class, () -> mock(UserRepository.class))
                .withBean(AccessEventPublisher.class, () -> mock(AccessEventPublisher.class))
                .withBean(GroupRepository.class, () -> mock(GroupRepository.class))
                .withBean(UserNotificationPort.class, () -> mock(UserNotificationPort.class))
                .withBean(AuthorizationUseCase.class, () -> mock(AuthorizationUseCase.class));
    }

    @Test
    void startupFailsWhenFrontendUrlIsMissing() {
        runner()
                .withPropertyValues("app.auth.allowed-email-domains=gmail.com")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(causeMessages(context.getStartupFailure()))
                            .anyMatch(message -> message.contains("APP_FRONTEND_URL")
                                    && message.contains("app.auth.frontend-url"));
                });
    }

    @Test
    void startupFailsWhenFrontendUrlIsBlank() {
        runner()
                .withPropertyValues(
                        "app.auth.allowed-email-domains=gmail.com",
                        "app.auth.frontend-url=   ")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(causeMessages(context.getStartupFailure()))
                            .anyMatch(message -> message.contains("APP_FRONTEND_URL"));
                });
    }

    @Test
    void startupSucceedsWhenFrontendUrlIsProvided() {
        runner()
                .withPropertyValues(
                        "app.auth.allowed-email-domains=gmail.com",
                        "app.auth.frontend-url=http://localhost:4200")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(AuthSettings.class).frontendUrl())
                            .isEqualTo("http://localhost:4200");
                });
    }

    private static List<String> causeMessages(Throwable throwable) {
        List<String> messages = new ArrayList<>();
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            messages.add(String.valueOf(current.getMessage()));
        }
        return messages;
    }
}
