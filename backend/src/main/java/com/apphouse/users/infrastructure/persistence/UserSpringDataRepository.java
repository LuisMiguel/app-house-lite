package com.apphouse.users.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositorio Spring Data de usuarios.
 */
public interface UserSpringDataRepository extends JpaRepository<UserJpaEntity, Long> {

    Optional<UserJpaEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByGroupId(Long groupId);

    List<UserJpaEntity> findByGroupIdOrderByIdAsc(Long groupId, Pageable pageable);

    long countByGroupId(Long groupId);
}
