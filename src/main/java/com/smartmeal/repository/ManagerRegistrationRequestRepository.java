package com.smartmeal.repository;

import com.smartmeal.entity.ManagerRegistrationRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Pending meal-manager registration applications. */
public interface ManagerRegistrationRequestRepository
        extends JpaRepository<ManagerRegistrationRequestEntity, Long> {

    List<ManagerRegistrationRequestEntity> findAllByOrderByCreatedAtAsc();

    boolean existsByUsernameIgnoreCase(String username);
}
