package com.smartmeal.repository;

import com.smartmeal.entity.SubscriptionPaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubscriptionPaymentRepository extends JpaRepository<SubscriptionPaymentEntity, Long> {

    List<SubscriptionPaymentEntity> findAllByOrderByRecordedAtDesc();

    List<SubscriptionPaymentEntity> findByManagerIdOrderByRecordedAtAsc(Long managerId);
}
