package com.apphouse.auth.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.apphouse.auth.application.service.AuthMeService;
import com.apphouse.auth.application.service.GoogleAuthenticationService;
import com.apphouse.auth.application.service.LogoutService;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.users.domain.port.out.UserNotificationPort;
import com.apphouse.users.domain.port.out.UserRepository;
import org.junit.jupiter.api.Test;

class AuthConfigurationTest {

    private final AuthConfiguration configuration = new AuthConfiguration();

    @Test
    void wiresAuthBeansWithDefaults() {
        AuthSettings settings = configuration.authSettings(
                "gmail.com,googlemail.com", "http://localhost:4200");
        AccessEventPublisher publisher = mock(AccessEventPublisher.class);
        UserRepository userRepository = mock(UserRepository.class);
        GroupRepository groupRepository = mock(GroupRepository.class);
        UserNotificationPort notificationPort = mock(UserNotificationPort.class);

        assertThat(settings.allowedEmailDomains()).containsExactly("gmail.com", "googlemail.com");
        assertThat(settings.frontendUrl()).isEqualTo("http://localhost:4200");
        assertThat(configuration.googleAuthenticationUseCase(
                        userRepository, publisher, groupRepository, notificationPort, settings))
                .isInstanceOf(GoogleAuthenticationService.class);
        assertThat(configuration.logoutUseCase(publisher))
                .isInstanceOf(LogoutService.class);
        assertThat(configuration.authMeUseCase(mock(AuthorizationUseCase.class), groupRepository))
                .isInstanceOf(AuthMeService.class);
    }

    @Test
    void rejectsEmptyAllowedDomainsAtStartup() {
        assertThatThrownBy(() -> configuration.authSettings("", "http://localhost:4200"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("allowed-email-domains");
    }

    @Test
    void rejectsMissingFrontendUrlAtStartup() {
        assertThatThrownBy(() -> configuration.authSettings("gmail.com", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_FRONTEND_URL")
                .hasMessageContaining("app.auth.frontend-url");
    }
}
