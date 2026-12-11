package com.smartmeal.repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import com.smartmeal.entity.MealEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Data access for the daily meal book, scoped per mess. */
public interface MealRepository extends JpaRepository<MealEntity, Long> {

        Optional<MealEntity> findByMemberIdAndMealDate(Long memberId, LocalDate mealDate);

        List<MealEntity> findByMemberIdOrderByMealDateDesc(Long memberId);

        List<MealEntity> findByMessOwnerIdAndMealDateBetweenOrderByMealDateAscMemberIdAsc(
                        Long messOwnerId, LocalDate from, LocalDate to);

        int deleteByMemberId(Long memberId);

        @Modifying
        @Transactional
        void deleteByMessOwnerId(Long messOwnerId);

        /** Legacy rows that still need a mess assigned (startup backfill). */
        List<MealEntity> findByMessOwnerIdIsNull();

        /** Total meals of ONE mess in a period (JPQL, not native SQL). */
        @Query("select coalesce(sum(m.breakfast + m.lunch + m.dinner), 0) from MealEntity m "
                        + "where m.messOwnerId = :messOwnerId and m.mealDate between :from and :to")
        long sumMealsBetween(@Param("messOwnerId") Long messOwnerId,
                        @Param("from") LocalDate from, @Param("to") LocalDate to);

        /** Total meals of ONE member in a period. */
        @Query("select coalesce(sum(m.breakfast + m.lunch + m.dinner), 0) from MealEntity m "
                        + "where m.memberId = :memberId and m.mealDate between :from and :to")
        long sumMealsOfMemberBetween(@Param("memberId") Long memberId,
                        @Param("from") LocalDate from,
                        @Param("to") LocalDate to);
}
