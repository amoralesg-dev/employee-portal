package com.rassini.employeeportal.repository;

import com.rassini.employeeportal.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio JPA para la entidad {@link UserEntity}.
 */
@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByUsername(String username);

    Optional<UserEntity> findByEmail(String email);

    List<UserEntity> findByUsernameIn(Collection<String> usernames);

    List<UserEntity> findByEmailIn(Collection<String> emails);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);
}
