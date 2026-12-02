package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Framework-agnostic port (Dependency Inversion). Pageable/Page are kept here as a
 * pragmatic exception - they're a generic abstraction, not a Hibernate/JPA-specific type.
 */
public interface UserRepository {

    User save(User user);

    Optional<User> findById(UUID id);

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    Page<User> findAll(Pageable pageable);
}
