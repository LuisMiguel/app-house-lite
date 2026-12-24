package com.apphouse.modules.infrastructure.bootstrap;

import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;

/**
 * Verifica al arrancar que todos los módulos declarados en código existen en la base de datos.
 *
 * <p>Se ejecuta antes que {@code InitialAdminRunner} (orden preferente) y no modifica datos. Si
 * falta alguno, lanza una excepción que enumera los códigos ausentes y detiene el arranque.</p>
 */
public class ModuleCatalogVerifier implements ApplicationRunner, Ordered {

    private static final Logger log = LoggerFactory.getLogger(ModuleCatalogVerifier.class);

    private final ModuleRepository moduleRepository;

    public ModuleCatalogVerifier(ModuleRepository moduleRepository) {
        this.moduleRepository = moduleRepository;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public void run(ApplicationArguments args) {
        Set<String> presentCodes = moduleRepository.findAll().stream()
                .map(Module::code)
                .collect(Collectors.toSet());
        List<String> missing = Arrays.stream(DeclaredModule.values())
                .map(DeclaredModule::code)
                .filter(code -> !presentCodes.contains(code))
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Missing modules declared in code: " + missing);
        }
        log.info("Module catalog verified: all declared modules exist in database");
    }
}
