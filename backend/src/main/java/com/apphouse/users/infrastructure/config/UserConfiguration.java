package com.apphouse.users.infrastructure.config;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.application.service.InitialAdminService;
import com.apphouse.users.application.service.UserAdministrationService;
import com.apphouse.users.application.service.UserVisibleModulesService;
import com.apphouse.users.domain.port.in.InitialAdminUseCase;
import com.apphouse.users.domain.port.in.UserAdministrationUseCase;
import com.apphouse.users.domain.port.in.UserModulesUseCase;
import com.apphouse.users.domain.port.out.UserModuleRoleRepository;
import com.apphouse.users.domain.port.out.UserNotificationPort;
import com.apphouse.users.domain.port.out.UserRepository;
import com.apphouse.users.infrastructure.notification.SmtpUserNotificationAdapter;
import com.apphouse.users.infrastructure.persistence.UserMapper;
import com.apphouse.users.infrastructure.persistence.UserModuleRoleMapper;
import com.apphouse.users.infrastructure.persistence.UserModuleRolePersistenceAdapter;
import com.apphouse.users.infrastructure.persistence.UserModuleRoleSpringDataRepository;
import com.apphouse.users.infrastructure.persistence.UserPersistenceAdapter;
import com.apphouse.users.infrastructure.persistence.UserSpringDataRepository;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Wiring de beans del dominio de usuarios (constructor injection, sin anotaciones en dominio).
 */
@Configuration
public class UserConfiguration {

    @Bean
    public UserMapper userMapper() {
        return new UserMapper();
    }

    @Bean
    public UserRepository userRepository(
            UserSpringDataRepository repository, UserMapper mapper) {
        return new UserPersistenceAdapter(repository, mapper);
    }

    @Bean
    public UserModuleRoleMapper userModuleRoleMapper() {
        return new UserModuleRoleMapper();
    }

    @Bean
    public UserModuleRoleRepository userModuleRoleRepository(
            UserModuleRoleSpringDataRepository repository, UserModuleRoleMapper mapper) {
        return new UserModuleRolePersistenceAdapter(repository, mapper);
    }

    @Bean
    public InitialAdminUseCase initialAdminUseCase(
            UserRepository userRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            GroupRepository groupRepository,
            ModuleRepository moduleRepository) {
        return new InitialAdminService(
                userRepository,
                userModuleRoleRepository,
                groupRepository,
                moduleRepository,
                Clock.systemUTC());
    }

    @Bean
    public UserModulesUseCase userModulesUseCase(
            AuthorizationUseCase authorizationUseCase,
            UserModuleRoleRepository userModuleRoleRepository,
            ModuleRepository moduleRepository) {
        return new UserVisibleModulesService(
                authorizationUseCase, userModuleRoleRepository, moduleRepository);
    }

    @Bean
    public UserNotificationPort userNotificationPort(
            JavaMailSender mailSender,
            @Value("${app.mail.from:no-reply@apphouse.local}") String from) {
        return new SmtpUserNotificationAdapter(mailSender, from);
    }

    @Bean
    public UserAdministrationUseCase userAdministrationUseCase(
            UserRepository userRepository,
            UserModuleRoleRepository userModuleRoleRepository,
            GroupRepository groupRepository,
            ModuleRepository moduleRepository,
            UserNotificationPort userNotificationPort,
            AuthorizationUseCase authorizationUseCase,
            AuditLogRecorder auditLogRecorder) {
        return new UserAdministrationService(
                userRepository,
                userModuleRoleRepository,
                groupRepository,
                moduleRepository,
                userNotificationPort,
                authorizationUseCase,
                auditLogRecorder,
                Clock.systemUTC());
    }
}
