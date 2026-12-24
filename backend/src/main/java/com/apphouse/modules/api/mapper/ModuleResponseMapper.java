package com.apphouse.modules.api.mapper;

import com.apphouse.modules.api.dto.ModuleResponse;
import com.apphouse.modules.domain.model.Module;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Traduce modelos de dominio {@link Module} a DTOs públicos {@link ModuleResponse}.
 */
@Component
public class ModuleResponseMapper {

    public ModuleResponse toResponse(Module module) {
        return new ModuleResponse(
                module.id(),
                module.code(),
                module.name(),
                module.description(),
                module.active(),
                module.version());
    }

    public List<ModuleResponse> toResponses(List<Module> modules) {
        return modules.stream().map(this::toResponse).toList();
    }
}
