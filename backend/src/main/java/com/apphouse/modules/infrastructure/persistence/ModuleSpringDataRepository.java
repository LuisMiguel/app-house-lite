package com.apphouse.modules.infrastructure.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositorio Spring Data de módulos.
 */
public interface ModuleSpringDataRepository extends JpaRepository<ModuleJpaEntity, Long> {

    Optional<ModuleJpaEntity> findByCode(String code);
}
