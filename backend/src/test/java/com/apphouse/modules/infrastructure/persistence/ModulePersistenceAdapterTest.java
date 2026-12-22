package com.apphouse.modules.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.modules.domain.model.Module;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ModulePersistenceAdapterTest {

    private final ModuleSpringDataRepository repository =
            mock(ModuleSpringDataRepository.class);
    private final ModulePersistenceAdapter adapter =
            new ModulePersistenceAdapter(repository, new ModuleMapper());

    @Test
    void findByCodeDelegatesAndMaps() {
        given(repository.findByCode("users"))
                .willReturn(Optional.of(new ModuleJpaEntity(1L, "users", "Users", null, true)));

        Optional<Module> result = adapter.findByCode("users");

        assertThat(result).map(Module::id).contains(1L);
    }

    @Test
    void findByCodeReturnsEmptyWhenMissing() {
        given(repository.findByCode("missing")).willReturn(Optional.empty());

        assertThat(adapter.findByCode("missing")).isEmpty();
    }

    @Test
    void findAllMapsAllRows() {
        given(repository.findAll()).willReturn(List.of(
                new ModuleJpaEntity(1L, "users", "Users", null, true),
                new ModuleJpaEntity(2L, "groups", "Groups", null, true)));

        List<Module> modules = adapter.findAll();

        assertThat(modules).extracting(Module::code).containsExactly("users", "groups");
    }

    @Test
    void saveMapsEntityAndResult() {
        Module module = new Module(null, "new", "New", null, true);
        given(repository.saveAndFlush(any(ModuleJpaEntity.class))).willAnswer(invocation -> {
            ModuleJpaEntity entity = invocation.getArgument(0);
            return new ModuleJpaEntity(
                    7L, entity.getCode(), entity.getName(), entity.getDescription(),
                    entity.isActive(), 1);
        });

        Module saved = adapter.save(module);

        ArgumentCaptor<ModuleJpaEntity> captor = ArgumentCaptor.forClass(ModuleJpaEntity.class);
        verify(repository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getId()).isNull();
        assertThat(captor.getValue().getCode()).isEqualTo("new");
        assertThat(captor.getValue().getVersion()).isZero();
        assertThat(saved.id()).isEqualTo(7L);
        assertThat(saved.version()).isEqualTo(1);
    }
}
