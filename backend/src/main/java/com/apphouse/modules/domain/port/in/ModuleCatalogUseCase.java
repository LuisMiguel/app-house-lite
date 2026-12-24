package com.apphouse.modules.domain.port.in;

import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.model.ModuleUpdateCommand;
import java.util.List;

/**
 * Puerto de entrada del catálogo de módulos: consulta y edición. No permite crear ni borrar.
 */
public interface ModuleCatalogUseCase {

    List<Module> listModules(String actorEmail);

    Module getModule(String actorEmail, String code);

    Module updateModule(String actorEmail, String code, ModuleUpdateCommand command);
}
