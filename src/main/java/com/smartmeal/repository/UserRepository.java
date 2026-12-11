package com.smartmeal.repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for users. Every list query is scoped to one
 * mess ({@code messOwnerId}) so managers never see each other's members.
 */
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    List<UserEntity> findByMessOwnerIdOrderByRoleAscFullNameAsc(Long messOwnerId);

    List<UserEntity> findByMessOwnerIdAndRoleOrderByFullNameAsc(Long messOwnerId, UserRole role);

    /** The super admin: the earliest ADMIN account. */
    Optional<UserEntity> findFirstByRoleOrderByIdAsc(UserRole role);

    /** Legacy rows that still need a mess assigned (startup backfill). */
    List<UserEntity> findByMessOwnerIdIsNull();

    List<UserEntity> findByRoleOrderByCreatedAtAsc(UserRole role);

    long countByMessOwnerId(Long messOwnerId);

    @Modifying
        @Transactional
        void deleteByMessOwnerId(Long messOwnerId);
}
