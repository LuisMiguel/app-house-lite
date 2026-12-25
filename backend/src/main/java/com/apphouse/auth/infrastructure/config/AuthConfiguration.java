package com.apphouse.auth.infrastructure.config;

import com.apphouse.auth.application.service.AuthMeService;
import com.apphouse.auth.application.service.GoogleAuthenticationService;
import com.apphouse.auth.application.service.LogoutService;
import com.apphouse.auth.domain.port.in.AuthMeUseCase;
import com.apphouse.auth.domain.port.in.GoogleAuthenticationUseCase;
import com.apphouse.auth.domain.port.in.LogoutUseCase;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.users.domain.port.out.UserNotificationPort;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring de beans del dominio auth (constructor injection, sin anotaciones en dominio).
 * El publicador de eventos de acceso lo aporta el módulo {@code audit}.
 */
@Configuration
public class AuthConfiguration {

    @Bean
    public AuthSettings authSettings(
            @Value("${app.auth.allowed-email-domains:gmail.com,googlemail.com}")
                    String allowedEmailDomains,
            @Value("${app.auth.success-redirect-uri:/}") String successRedirectUri) {
        return AuthSettings.from(allowedEmailDomains, successRedirectUri);
    }

    @Bean
    public GoogleAuthenticationUseCase googleAuthenticationUseCase(
            UserRepository userRepository,
            AccessEventPublisher accessEventPublisher,
            GroupRepository groupRepository,
            UserNotificationPort userNotificationPort,
            AuthSettings authSettings) {
        return new GoogleAuthenticationService(
                userRepository,
                accessEventPublisher,
                groupRepository,
                userNotificationPort,
                authSettings.allowedEmailDomains(),
                Clock.systemUTC());
    }

    @Bean
    public LogoutUseCase logoutUseCase(AccessEventPublisher accessEventPublisher) {
        return new LogoutService(accessEventPublisher, Clock.systemUTC());
    }

    @Bean
    public AuthMeUseCase authMeUseCase(
            AuthorizationUseCase authorizationUseCase, GroupRepository groupRepository) {
        return new AuthMeService(authorizationUseCase, groupRepository);
    }
}
