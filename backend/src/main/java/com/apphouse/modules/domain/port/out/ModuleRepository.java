package com.apphouse.modules.domain.port.out;

import com.apphouse.modules.domain.model.Module;
import java.util.List;
import java.util.Optional;

/**
 * Puerto de persistencia de módulos. Expone modelos de dominio, nunca entidades JPA.
 */
public interface ModuleRepository {

    Optional<Module> findByCode(String code);

    List<Module> findAll();

    Module save(Module module);
}
