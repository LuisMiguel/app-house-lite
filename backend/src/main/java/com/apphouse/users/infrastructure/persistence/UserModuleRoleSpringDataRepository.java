package com.apphouse.users.infrastructure.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositorio Spring Data de roles por usuario y módulo.
 */
public interface UserModuleRoleSpringDataRepository
        extends JpaRepository<UserModuleRoleJpaEntity, UserModuleRoleId> {

    List<UserModuleRoleJpaEntity> findByUserId(Long userId);

    @Query(value = """
            SELECT EXISTS (
                SELECT 1
                FROM user_module_role r
                JOIN app_module m ON m.id = r.module_id
                WHERE r.role = 'ADMIN' AND m.code = :moduleCode
            )
            """, nativeQuery = true)
    boolean existsAdminForModule(@Param("moduleCode") String moduleCode);
}
