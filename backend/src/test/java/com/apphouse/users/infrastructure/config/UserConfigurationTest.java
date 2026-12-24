package com.apphouse.users.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.users.application.service.InitialAdminService;
import com.apphouse.users.application.service.UserAccessResolver;
import com.apphouse.users.application.service.UserAdministrationService;
import com.apphouse.users.application.service.UserVisibleModulesService;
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
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

class UserConfigurationTest {

    @Test
    void createsBeansForUsersDomain() {
        UserConfiguration configuration = new UserConfiguration();
        UserMapper userMapper = configuration.userMapper();
        UserRepository userRepository =
                configuration.userRepository(mock(UserSpringDataRepository.class), userMapper);
        UserModuleRoleMapper roleMapper = configuration.userModuleRoleMapper();
        UserModuleRoleRepository roleRepository = configuration.userModuleRoleRepository(
                mock(UserModuleRoleSpringDataRepository.class), roleMapper);

        ModuleRepository moduleRepository = mock(ModuleRepository.class);
        GroupRepository groupRepository = mock(GroupRepository.class);
        assertThat(userMapper).isNotNull();
        assertThat(userRepository).isInstanceOf(UserPersistenceAdapter.class);
        assertThat(roleMapper).isNotNull();
        assertThat(roleRepository).isInstanceOf(UserModuleRolePersistenceAdapter.class);
        assertThat(configuration.initialAdminUseCase(
                        userRepository,
                        roleRepository,
                        groupRepository,
                        moduleRepository))
                .isInstanceOf(InitialAdminService.class);
        UserModulesUseCase userModulesUseCase = configuration.userModulesUseCase(
                userRepository, roleRepository, moduleRepository);
        assertThat(userModulesUseCase).isInstanceOf(UserVisibleModulesService.class);

        UserNotificationPort notificationPort = configuration.userNotificationPort(
                mock(JavaMailSender.class), "no-reply@apphouse.local");
        assertThat(notificationPort).isInstanceOf(SmtpUserNotificationAdapter.class);
        UserAccessResolver accessResolver = configuration.userAccessResolver(
                groupRepository, userRepository, roleRepository, moduleRepository);
        assertThat(accessResolver).isNotNull();
        UserAdministrationUseCase administrationUseCase = configuration.userAdministrationUseCase(
                userRepository,
                roleRepository,
                groupRepository,
                moduleRepository,
                notificationPort,
                accessResolver);
        assertThat(administrationUseCase).isInstanceOf(UserAdministrationService.class);
    }
}
