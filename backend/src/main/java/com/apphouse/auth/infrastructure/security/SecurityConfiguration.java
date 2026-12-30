package com.apphouse.auth.infrastructure.security;

import com.apphouse.auth.domain.port.in.GoogleAuthenticationUseCase;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import com.apphouse.auth.infrastructure.config.AuthSettings;
import com.apphouse.users.domain.port.out.UserRepository;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Configuración de seguridad: login OAuth2/OIDC con Google, sesión HTTP en servidor (ADR-012),
 * redirecciones fijas al frontend, CSRF por cookie/cabecera con el matcher por defecto de Spring
 * Security (métodos no seguros en todas las rutas, con {@code GET}/{@code HEAD}/{@code OPTIONS}/
 * {@code TRACE} exentos; sin CORS, mismo origen) y respuestas 401/403 uniformes vía el
 * {@code @RestControllerAdvice}.
 */
@Configuration
public class SecurityConfiguration {

    public static final String[] PUBLIC_PATHS = {
        "/oauth2/authorization/**",
        "/login/oauth2/code/**",
        "/api/v1/ping",
        "/api/v1/mailbox/oauth/callback",
        "/actuator/health/**",
        "/error",
        "/v3/api-docs/**",
        "/swagger-ui/**"
    };

    @Bean
    public GoogleIdentityMapper googleIdentityMapper() {
        return new GoogleIdentityMapper();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public FrontendRedirects frontendRedirects(AuthSettings authSettings) {
        return new FrontendRedirects(authSettings.frontendUrl());
    }

    @Bean
    public AuthenticationEntryPoint authEntryPoint(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver) {
        return new AuthEntryPoint(handlerExceptionResolver);
    }

    @Bean
    public AccessDeniedHandler authAccessDeniedHandler(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver) {
        return new AuthAccessDeniedHandler(handlerExceptionResolver);
    }

    @Bean
    public OAuth2LoginSuccessHandler oauth2LoginSuccessHandler(
            GoogleAuthenticationUseCase googleAuthenticationUseCase,
            GoogleIdentityMapper googleIdentityMapper,
            SecurityContextRepository securityContextRepository,
            FrontendRedirects frontendRedirects) {
        return new OAuth2LoginSuccessHandler(
                googleAuthenticationUseCase,
                googleIdentityMapper,
                securityContextRepository,
                frontendRedirects);
    }

    @Bean
    public OAuth2LoginFailureHandler oauth2LoginFailureHandler(
            AccessEventPublisher accessEventPublisher,
            FrontendRedirects frontendRedirects) {
        return new OAuth2LoginFailureHandler(
                accessEventPublisher, Clock.systemUTC(), frontendRedirects);
    }

    @Bean
    public ApprovedUserFilter approvedUserFilter(
            UserRepository userRepository,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver) {
        return new ApprovedUserFilter(userRepository, handlerExceptionResolver);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            OAuth2LoginSuccessHandler successHandler,
            OAuth2LoginFailureHandler failureHandler,
            AuthenticationEntryPoint authEntryPoint,
            AccessDeniedHandler authAccessDeniedHandler,
            SecurityContextRepository securityContextRepository,
            ApprovedUserFilter approvedUserFilter)
            throws Exception {
        CsrfTokenRequestAttributeHandler csrfRequestHandler = new CsrfTokenRequestAttributeHandler();
        // Token CSRF plano en cookie XSRF-TOKEN (legible por JavaScript) y cabecera X-XSRF-TOKEN
        // (sin ofuscación XOR), cargado en cada petición para que el cliente pueda leerlo.
        csrfRequestHandler.setCsrfRequestAttributeName(null);
        http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated())
                .oauth2Login(oauth -> oauth
                        .securityContextRepository(securityContextRepository)
                        .successHandler(successHandler)
                        .failureHandler(failureHandler))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(csrfRequestHandler))
                .logout(logout -> logout.disable())
                .securityContext(context -> context
                        .securityContextRepository(securityContextRepository))
                .addFilterAfter(approvedUserFilter, AnonymousAuthenticationFilter.class)
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authEntryPoint)
                        .accessDeniedHandler(authAccessDeniedHandler));
        return http.build();
    }
}
