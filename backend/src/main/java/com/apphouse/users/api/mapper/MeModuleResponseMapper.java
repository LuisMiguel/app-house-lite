package com.apphouse.users.api.mapper;

import com.apphouse.users.api.dto.MeModuleResponse;
import com.apphouse.users.domain.model.UserVisibleModule;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Traduce los módulos visibles de dominio a DTOs públicos {@link MeModuleResponse}.
 */
@Component
public class MeModuleResponseMapper {

    public MeModuleResponse toResponse(UserVisibleModule module) {
        return new MeModuleResponse(
                module.id(),
                module.code(),
                module.name(),
                module.description(),
                module.active(),
                module.version(),
                module.role().name());
    }

    public List<MeModuleResponse> toResponses(List<UserVisibleModule> modules) {
        return modules.stream().map(this::toResponse).toList();
    }
}
