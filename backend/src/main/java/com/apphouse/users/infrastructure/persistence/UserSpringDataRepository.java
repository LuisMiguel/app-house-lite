package com.apphouse.users.infrastructure.persistence;

import com.apphouse.users.domain.model.UserStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositorio Spring Data de usuarios.
 */
public interface UserSpringDataRepository
        extends JpaRepository<UserJpaEntity, Long>, JpaSpecificationExecutor<UserJpaEntity> {

    Optional<UserJpaEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByGroupId(Long groupId);

    List<UserJpaEntity> findByGroupIdOrderByIdAsc(Long groupId, Pageable pageable);

    long countByGroupId(Long groupId);

    @Query(value = """
            SELECT u.* FROM app_user u
            JOIN user_module_role r ON r.user_id = u.id
            JOIN app_module m ON m.id = r.module_id
            WHERE u.status = 'APPROVED' AND r.role = 'ADMIN'
              AND m.code = :moduleCode AND u.group_id = :groupId
            ORDER BY u.id ASC
            """, nativeQuery = true)
    List<UserJpaEntity> findApprovedAdminsForModuleInGroup(
            @Param("moduleCode") String moduleCode, @Param("groupId") Long groupId);
}
