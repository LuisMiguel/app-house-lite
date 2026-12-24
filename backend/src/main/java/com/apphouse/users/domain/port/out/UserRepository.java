package com.apphouse.users.domain.port.out;

import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserQuery;
import java.util.List;
import java.util.Optional;

/**
 * Puerto de persistencia de usuarios. Expone modelos de dominio, nunca entidades JPA.
 */
public interface UserRepository {

    Optional<User> findByEmail(String email);

    Optional<User> findById(Long id);

    boolean existsByEmail(String email);

    boolean existsByGroupId(Long groupId);

    List<User> findByGroupId(Long groupId, int page, int size);

    long countByGroupId(Long groupId);

    List<User> findVisible(UserQuery query, int page, int size);

    long countVisible(UserQuery query);

    List<User> findApprovedAdminsForModuleInGroup(String moduleCode, Long groupId);

    User save(User user);
}
