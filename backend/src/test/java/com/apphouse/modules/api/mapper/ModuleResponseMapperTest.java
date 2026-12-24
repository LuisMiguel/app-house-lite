package com.apphouse.modules.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.modules.api.dto.ModuleResponse;
import com.apphouse.modules.domain.model.Module;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModuleResponseMapperTest {

    private final ModuleResponseMapper mapper = new ModuleResponseMapper();

    @Test
    void mapsModuleToResponse() {
        Module module = new Module(3L, "modules", "Modules", "Modules module", true, 2);

        ModuleResponse response = mapper.toResponse(module);

        assertThat(response.id()).isEqualTo(3L);
        assertThat(response.code()).isEqualTo("modules");
        assertThat(response.name()).isEqualTo("Modules");
        assertThat(response.description()).isEqualTo("Modules module");
        assertThat(response.active()).isTrue();
        assertThat(response.version()).isEqualTo(2);
    }

    @Test
    void mapsListOfModulesToResponses() {
        List<ModuleResponse> responses = mapper.toResponses(List.of(
                new Module(1L, "users", "Users", null, true, 0),
                new Module(2L, "groups", "Groups", null, false, 1)));

        assertThat(responses).extracting(ModuleResponse::code)
                .containsExactly("users", "groups");
    }
}
