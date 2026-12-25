package com.apphouse.users.infrastructure.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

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

    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO user_module_role (user_id, module_id, role)
            VALUES (:userId, :moduleId, :role)
            ON CONFLICT (user_id, module_id)
            DO UPDATE SET role = EXCLUDED.role
            """, nativeQuery = true)
    void upsert(
            @Param("userId") Long userId,
            @Param("moduleId") Long moduleId,
            @Param("role") String role);

    @Modifying
    @Transactional
    @Query("DELETE FROM UserModuleRoleJpaEntity r "
            + "WHERE r.userId = :userId AND r.moduleId = :moduleId")
    void deleteByUserIdAndModuleId(
            @Param("userId") Long userId, @Param("moduleId") Long moduleId);

    @Modifying
    @Transactional
    @Query("DELETE FROM UserModuleRoleJpaEntity r WHERE r.userId = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Query(value = """
            SELECT EXISTS (
                SELECT 1
                FROM user_module_role r
                JOIN app_module m ON m.id = r.module_id
                JOIN app_user u ON u.id = r.user_id
                WHERE r.role = 'ADMIN' AND m.code = :moduleCode
                  AND u.status = 'APPROVED' AND u.id <> :excludedUserId
            )
            """, nativeQuery = true)
    boolean existsApprovedAdminForModuleExcluding(
            @Param("moduleCode") String moduleCode,
            @Param("excludedUserId") Long excludedUserId);
}
