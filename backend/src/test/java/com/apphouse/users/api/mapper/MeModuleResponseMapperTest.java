package com.apphouse.users.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.users.api.dto.MeModuleResponse;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.UserVisibleModule;
import java.util.List;
import org.junit.jupiter.api.Test;

class MeModuleResponseMapperTest {

    private final MeModuleResponseMapper mapper = new MeModuleResponseMapper();

    @Test
    void mapsVisibleModuleToResponseWithRoleName() {
        UserVisibleModule module = new UserVisibleModule(
                4L, "reports", "Reports", "Reports module", true, 5, ModuleRole.ADMIN);

        MeModuleResponse response = mapper.toResponse(module);

        assertThat(response.id()).isEqualTo(4L);
        assertThat(response.code()).isEqualTo("reports");
        assertThat(response.name()).isEqualTo("Reports");
        assertThat(response.description()).isEqualTo("Reports module");
        assertThat(response.active()).isTrue();
        assertThat(response.version()).isEqualTo(5);
        assertThat(response.role()).isEqualTo("ADMIN");
    }

    @Test
    void mapsListOfVisibleModulesToResponses() {
        List<MeModuleResponse> responses = mapper.toResponses(List.of(
                new UserVisibleModule(1L, "users", "Users", null, true, 0, ModuleRole.READER),
                new UserVisibleModule(2L, "groups", "Groups", null, true, 1, ModuleRole.ADMIN)));

        assertThat(responses).extracting(MeModuleResponse::code)
                .containsExactly("users", "groups");
        assertThat(responses).extracting(MeModuleResponse::role)
                .containsExactly("READER", "ADMIN");
    }
}
