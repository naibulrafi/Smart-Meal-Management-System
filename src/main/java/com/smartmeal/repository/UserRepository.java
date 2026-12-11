package com.smartmeal.repository;

import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for users.
 *
 * <p>
 * SYLLABUS ----- Interface-based abstraction: we write NO SQL. Spring
 * generates the implementation at startup by reading the method names
 * ({@code findByUsername}, {@code findByRoleOrderByFullNameAsc}, ...).
 * </p>
 */
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    List<UserEntity> findByRoleOrderByFullNameAsc(UserRole role);

    List<UserEntity> findAllByOrderByRoleAscFullNameAsc();
}
