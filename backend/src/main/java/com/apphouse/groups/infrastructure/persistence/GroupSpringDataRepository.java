package com.apphouse.groups.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositorio Spring Data de grupos. La consulta del subárbol usa una CTE recursiva PostgreSQL.
 */
public interface GroupSpringDataRepository extends JpaRepository<GroupJpaEntity, Long> {

    Optional<GroupJpaEntity> findByParentIdIsNull();

    boolean existsByParentId(Long parentId);

    boolean existsByParentIdAndName(Long parentId, String name);

    boolean existsByParentIdAndNameAndIdNot(Long parentId, String name, Long id);

    @Query(value = """
            WITH RECURSIVE subtree AS (
                SELECT id FROM app_group WHERE id = :groupId
                UNION
                SELECT g.id
                FROM app_group g
                JOIN subtree s ON g.parent_id = s.id
            )
            SELECT g.*
            FROM app_group g
            JOIN subtree s ON g.id = s.id
            """, nativeQuery = true)
    List<GroupJpaEntity> findSubtreeIncludingSelf(@Param("groupId") Long groupId);
}
