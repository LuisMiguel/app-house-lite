package com.apphouse.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.UserModuleRole;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class UserModuleRolePersistenceAdapterTest {

    private final UserModuleRoleSpringDataRepository repository =
            mock(UserModuleRoleSpringDataRepository.class);
    private final UserModuleRolePersistenceAdapter adapter =
            new UserModuleRolePersistenceAdapter(repository, new UserModuleRoleMapper());

    @Test
    void findByUserIdDelegatesAndMaps() {
        given(repository.findByUserId(1L)).willReturn(List.of(
                new UserModuleRoleJpaEntity(1L, 10L, ModuleRole.ADMIN),
                new UserModuleRoleJpaEntity(1L, 11L, ModuleRole.READER)));

        List<UserModuleRole> roles = adapter.findByUserId(1L);

        assertThat(roles).containsExactly(
                new UserModuleRole(1L, 10L, ModuleRole.ADMIN),
                new UserModuleRole(1L, 11L, ModuleRole.READER));
    }

    @Test
    void existsAdminForModuleDelegates() {
        given(repository.existsAdminForModule("users")).willReturn(true);

        assertThat(adapter.existsAdminForModule("users")).isTrue();
        verify(repository).existsAdminForModule("users");
    }

    @Test
    void saveMapsEntityAndResult() {
        given(repository.save(any(UserModuleRoleJpaEntity.class))).willAnswer(invocation -> {
            UserModuleRoleJpaEntity entity = invocation.getArgument(0);
            return new UserModuleRoleJpaEntity(
                    entity.getUserId(), entity.getModuleId(), entity.getRole());
        });

        UserModuleRole saved =
                adapter.save(new UserModuleRole(2L, 20L, ModuleRole.ADMIN));

        ArgumentCaptor<UserModuleRoleJpaEntity> captor =
                ArgumentCaptor.forClass(UserModuleRoleJpaEntity.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(2L);
        assertThat(captor.getValue().getModuleId()).isEqualTo(20L);
        assertThat(captor.getValue().getRole()).isEqualTo(ModuleRole.ADMIN);
        assertThat(saved).isEqualTo(new UserModuleRole(2L, 20L, ModuleRole.ADMIN));
    }

    @Test
    void upsertDelegatesWithRoleName() {
        adapter.upsert(new UserModuleRole(2L, 20L, ModuleRole.READER));

        verify(repository).upsert(2L, 20L, "READER");
    }

    @Test
    void deletesDelegate() {
        adapter.deleteByUserIdAndModuleId(2L, 20L);
        adapter.deleteByUserId(2L);

        verify(repository).deleteByUserIdAndModuleId(2L, 20L);
        verify(repository).deleteByUserId(2L);
    }

    @Test
    void existsApprovedAdminForModuleExcludingDelegates() {
        given(repository.existsApprovedAdminForModuleExcluding("users", 2L)).willReturn(true);

        assertThat(adapter.existsApprovedAdminForModuleExcluding("users", 2L)).isTrue();
    }
}
