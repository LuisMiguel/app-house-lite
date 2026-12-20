package com.apphouse.users.domain.port.out;

import com.apphouse.users.domain.model.User;
import java.util.Optional;

/**
 * Puerto de persistencia de usuarios. Expone modelos de dominio, nunca entidades JPA.
 */
public interface UserRepository {

    Optional<User> findByEmail(String email);

    Optional<User> findById(Long id);

    boolean existsByEmail(String email);

    User save(User user);
}
